/* ── Class Header ───────────────────────── */
/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.IllegalOrphanException;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Payment;
import java.io.Serializable;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;
import dto.Paymentmethod;
import dto.Ticket;
import dto.Refundexception;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import constants.SQLCommands;

/**
 * Controller class for managing Payment entities via JPA.
 * Responsible for handling all persistence logic connected to financial transactions,
 * report data aggregation, and database relational constraints concerning tickets and refunds.
 *
 * @author Walter Otter
 */
public class PaymentJpaController implements Serializable {

    public PaymentJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    /**
     * Initializes a new EntityManager object for executing queries.
     * Starts the persistence context required for JPA operations.
     *
     * @return a newly created EntityManager
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Core CRUD Operations ───────────────────────── */

    /**
     * Persists a new Payment entity into the database context.
     * Coordinates the persistence of relationship collections such as refund exceptions.
     *
     * @param payment the Payment object to be created
     * @throws IllegalOrphanException if the ticket relation conflicts with existing database rules
     * @throws PreexistingEntityException if a payment already exists
     * @throws Exception if a database operation fails
     */
    public void create(Payment payment) throws IllegalOrphanException, PreexistingEntityException, Exception {
        if (payment.getRefundexceptionList() == null) {
            payment.setRefundexceptionList(new ArrayList<Refundexception>());
        }
        
        // Ensure strictly one-to-one or valid non-nullable association mapping
        List<String> illegalOrphanMessages = null;
        Ticket ticketIdOrphanCheck = payment.getTicketId();
        if (ticketIdOrphanCheck != null) {
            Payment oldPaymentOfTicketId = ticketIdOrphanCheck.getPayment();
            if (oldPaymentOfTicketId != null) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("The Ticket " + ticketIdOrphanCheck + " already has an item of type Payment whose ticketId column cannot be null. Please make another selection for the ticketId field.");
            }
        }
        if (illegalOrphanMessages != null) {
            throw new IllegalOrphanException(illegalOrphanMessages);
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            // Obtain explicit reference points before merging mapped relationships
            Paymentmethod paymentMethodId = payment.getPaymentMethodId();
            if (paymentMethodId != null) {
                paymentMethodId = em.getReference(paymentMethodId.getClass(), paymentMethodId.getPaymentMethodId());
                payment.setPaymentMethodId(paymentMethodId);
            }
            Ticket ticketId = payment.getTicketId();
            if (ticketId != null) {
                ticketId = em.getReference(ticketId.getClass(), ticketId.getTicketId());
                payment.setTicketId(ticketId);
            }
            List<Refundexception> attachedRefundexceptionList = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionListRefundexceptionToAttach : payment.getRefundexceptionList()) {
                refundexceptionListRefundexceptionToAttach = em.getReference(refundexceptionListRefundexceptionToAttach.getClass(), refundexceptionListRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionList.add(refundexceptionListRefundexceptionToAttach);
            }
            payment.setRefundexceptionList(attachedRefundexceptionList);
            em.persist(payment);
            
            // Adjust the inverse connections to sync in-memory components
            if (paymentMethodId != null) {
                paymentMethodId.getPaymentList().add(payment);
                paymentMethodId = em.merge(paymentMethodId);
            }
            if (ticketId != null) {
                ticketId.setPayment(payment);
                ticketId = em.merge(ticketId);
            }
            for (Refundexception refundexceptionListRefundexception : payment.getRefundexceptionList()) {
                Payment oldPaymentIdOfRefundexceptionListRefundexception = refundexceptionListRefundexception.getPaymentId();
                refundexceptionListRefundexception.setPaymentId(payment);
                refundexceptionListRefundexception = em.merge(refundexceptionListRefundexception);
                if (oldPaymentIdOfRefundexceptionListRefundexception != null) {
                    oldPaymentIdOfRefundexceptionListRefundexception.getRefundexceptionList().remove(refundexceptionListRefundexception);
                    oldPaymentIdOfRefundexceptionListRefundexception = em.merge(oldPaymentIdOfRefundexceptionListRefundexception);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findPayment(payment.getPaymentId()) != null) {
                throw new PreexistingEntityException("Payment " + payment + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing Payment entity in the database.
     * Prevents orphan violations regarding dependent Ticket entities.
     *
     * @param payment the detached Payment entity with modifications
     * @throws IllegalOrphanException if the update violates foreign key referential rules
     * @throws NonexistentEntityException if the Payment row lacks a corresponding record
     * @throws Exception if a persistence error occurs
     */
    public void edit(Payment payment) throws IllegalOrphanException, NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            // Obtain original data version to compare and isolate reference transitions
            Payment persistentPayment = em.find(Payment.class, payment.getPaymentId());
            Paymentmethod paymentMethodIdOld = persistentPayment.getPaymentMethodId();
            Paymentmethod paymentMethodIdNew = payment.getPaymentMethodId();
            Ticket ticketIdOld = persistentPayment.getTicketId();
            Ticket ticketIdNew = payment.getTicketId();
            List<Refundexception> refundexceptionListOld = persistentPayment.getRefundexceptionList();
            List<Refundexception> refundexceptionListNew = payment.getRefundexceptionList();
            
            // Enforce constraints against duplicating ticket mapping connections
            List<String> illegalOrphanMessages = null;
            if (ticketIdNew != null && !ticketIdNew.equals(ticketIdOld)) {
                Payment oldPaymentOfTicketId = ticketIdNew.getPayment();
                if (oldPaymentOfTicketId != null) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("The Ticket " + ticketIdNew + " already has an item of type Payment whose ticketId column cannot be null. Please make another selection for the ticketId field.");
                }
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            if (paymentMethodIdNew != null) {
                paymentMethodIdNew = em.getReference(paymentMethodIdNew.getClass(), paymentMethodIdNew.getPaymentMethodId());
                payment.setPaymentMethodId(paymentMethodIdNew);
            }
            if (ticketIdNew != null) {
                ticketIdNew = em.getReference(ticketIdNew.getClass(), ticketIdNew.getTicketId());
                payment.setTicketId(ticketIdNew);
            }
            List<Refundexception> attachedRefundexceptionListNew = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionListNewRefundexceptionToAttach : refundexceptionListNew) {
                refundexceptionListNewRefundexceptionToAttach = em.getReference(refundexceptionListNewRefundexceptionToAttach.getClass(), refundexceptionListNewRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionListNew.add(refundexceptionListNewRefundexceptionToAttach);
            }
            refundexceptionListNew = attachedRefundexceptionListNew;
            payment.setRefundexceptionList(refundexceptionListNew);
            payment = em.merge(payment);
            
            // Adjust older references to safely discard previous mapped collections
            if (paymentMethodIdOld != null && !paymentMethodIdOld.equals(paymentMethodIdNew)) {
                paymentMethodIdOld.getPaymentList().remove(payment);
                paymentMethodIdOld = em.merge(paymentMethodIdOld);
            }
            if (paymentMethodIdNew != null && !paymentMethodIdNew.equals(paymentMethodIdOld)) {
                paymentMethodIdNew.getPaymentList().add(payment);
                paymentMethodIdNew = em.merge(paymentMethodIdNew);
            }
            if (ticketIdOld != null && !ticketIdOld.equals(ticketIdNew)) {
                ticketIdOld.setPayment(null);
                ticketIdOld = em.merge(ticketIdOld);
            }
            if (ticketIdNew != null && !ticketIdNew.equals(ticketIdOld)) {
                ticketIdNew.setPayment(payment);
                ticketIdNew = em.merge(ticketIdNew);
            }
            for (Refundexception refundexceptionListOldRefundexception : refundexceptionListOld) {
                if (!refundexceptionListNew.contains(refundexceptionListOldRefundexception)) {
                    refundexceptionListOldRefundexception.setPaymentId(null);
                    refundexceptionListOldRefundexception = em.merge(refundexceptionListOldRefundexception);
                }
            }
            for (Refundexception refundexceptionListNewRefundexception : refundexceptionListNew) {
                if (!refundexceptionListOld.contains(refundexceptionListNewRefundexception)) {
                    Payment oldPaymentIdOfRefundexceptionListNewRefundexception = refundexceptionListNewRefundexception.getPaymentId();
                    refundexceptionListNewRefundexception.setPaymentId(payment);
                    refundexceptionListNewRefundexception = em.merge(refundexceptionListNewRefundexception);
                    if (oldPaymentIdOfRefundexceptionListNewRefundexception != null && !oldPaymentIdOfRefundexceptionListNewRefundexception.equals(payment)) {
                        oldPaymentIdOfRefundexceptionListNewRefundexception.getRefundexceptionList().remove(refundexceptionListNewRefundexception);
                        oldPaymentIdOfRefundexceptionListNewRefundexception = em.merge(oldPaymentIdOfRefundexceptionListNewRefundexception);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = payment.getPaymentId();
                if (findPayment(id) == null) {
                    throw new NonexistentEntityException("The payment with id " + id + " no longer exists.");
                }
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Removes a Payment entity from the database.
     * Clears reference mapping relationships beforehand.
     *
     * @param id the identifier mapping to the payment
     * @throws NonexistentEntityException if the payment record does not exist
     */
    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Payment payment;
            try {
                payment = em.getReference(Payment.class, id);
                payment.getPaymentId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The payment with id " + id + " no longer exists.", enfe);
            }
            Paymentmethod paymentMethodId = payment.getPaymentMethodId();
            if (paymentMethodId != null) {
                paymentMethodId.getPaymentList().remove(payment);
                paymentMethodId = em.merge(paymentMethodId);
            }
            Ticket ticketId = payment.getTicketId();
            if (ticketId != null) {
                ticketId.setPayment(null);
                ticketId = em.merge(ticketId);
            }
            List<Refundexception> refundexceptionList = payment.getRefundexceptionList();
            for (Refundexception refundexceptionListRefundexception : refundexceptionList) {
                refundexceptionListRefundexception.setPaymentId(null);
                refundexceptionListRefundexception = em.merge(refundexceptionListRefundexception);
            }
            em.remove(payment);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Retrieval Operations ───────────────────────── */

    /**
     * Obtains all recorded Payment entities.
     *
     * @return a List containing every Payment entity
     */
    public List<Payment> findPaymentEntities() {
        return findPaymentEntities(true, -1, -1);
    }

    /**
     * Obtains a subset of Payment entities implementing pagination offset.
     *
     * @param maxResults the limit of records to return
     * @param firstResult the starting position mapping
     * @return the paginated list of Payment entities
     */
    public List<Payment> findPaymentEntities(int maxResults, int firstResult) {
        return findPaymentEntities(false, maxResults, firstResult);
    }

    /**
     * Executes the JPA CriteriaQuery retrieving Payment members.
     *
     * @param all boolean controlling whether to fetch everything
     * @param maxResults upper limit for pagination
     * @param firstResult offset parameter for pagination
     * @return the matched Payment records
     */
    private List<Payment> findPaymentEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Payment.class));
            Query q = em.createQuery(cq);
            if (!all) {
                q.setMaxResults(maxResults);
                q.setFirstResult(firstResult);
            }
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Checks the entity manager for a matching Payment key.
     *
     * @param id the unique primary key identifier
     * @return the resolved Payment, or null if omitted
     */
    public Payment findPayment(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Payment.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Counts all existing Payment entities stored in the persistence context.
     *
     * @return the integer sum of rows
     */
    public int getPaymentCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Payment> rt = cq.from(Payment.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /* ── Staff Dashboard Queries ───────────────────────── */

    /**
     * Returns the sum of finalAmount for all paid payments.
     * Uses {@link utils.SQLCommands#STAFF_DASHBOARD_TOTAL_PAID_REVENUE}.
     *
     * @return the total paid revenue as BigDecimal, or zero if none
     */
    public BigDecimal getTotalPaidRevenue() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(constants.SQLCommands.STAFF_DASHBOARD_TOTAL_PAID_REVENUE, BigDecimal.class)
                .getSingleResult();
        } finally {
            em.close();
        }
    }

    /**
     * Returns the sum of finalAmount for paid payments whose
     * payment time falls within the supplied date range.
     * Uses {@link utils.SQLCommands#STAFF_DASHBOARD_TODAY_PAID_REVENUE}.
     *
     * @param todayStart    the start of the target date (inclusive)
     * @param tomorrowStart the start of the next day (exclusive)
     * @return the paid revenue for the date range as BigDecimal, or zero
     */
    public BigDecimal getTodayPaymentRevenue(Date todayStart, Date tomorrowStart) {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(constants.SQLCommands.STAFF_DASHBOARD_TODAY_PAID_REVENUE, BigDecimal.class)
                .setParameter("todayStart", todayStart)
                .setParameter("tomorrowStart", tomorrowStart)
                .getSingleResult();
        } finally {
            em.close();
        }
    }

    /**
     * Returns total, paid, unpaid payment counts for the supplied date range.
     * Evaluates {@link utils.SQLCommands#STAFF_DASHBOARD_TODAY_PAYMENT_COUNTS}.
     *
     * @param todayStart    the start of the target date (inclusive)
     * @param tomorrowStart the start of the next day (exclusive)
     * @return an integer array where index 0 = total, 1 = paid, 2 = unpaid
     */
    public int[] getTodayPaymentCounts(Date todayStart, Date tomorrowStart) {
        EntityManager em = getEntityManager();
        try {
            List<Object[]> rows = em.createQuery(constants.SQLCommands.STAFF_DASHBOARD_TODAY_PAYMENT_COUNTS, Object[].class)
                .setParameter("todayStart", todayStart)
                .setParameter("tomorrowStart", tomorrowStart)
                .getResultList();
            if (rows.isEmpty()) {
                return new int[] {0, 0, 0};
            }
            Object[] row = rows.get(0);
            return new int[] {
                ((Number) row[0]).intValue(),
                ((Number) row[1]).intValue(),
                ((Number) row[2]).intValue()
            };
        } finally {
            em.close();
        }
    }

    /* ── Reporting Aggregation Methods ───────────────────────── */

    /**
     * Generates the administrative report summarizing payment and ticket data over a given range.
     * Pulls data mapping from separate native queries resolving metrics by day, month, and vehicle classifications.
     *
     * @param startDate inclusive start local date
     * @param endDate inclusive end local date
     * @return the ReportData object compiling all performance metrics
     */
    public ReportData generateReport(LocalDate startDate, LocalDate endDate) {
        // Adjust bounds translating temporal definitions to precise timestamp spans
        Date start = Date.from(startDate.atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date end = Date.from(endDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
        EntityManager em = getEntityManager();
        try {
            ReportData report = new ReportData(startDate.toString(), endDate.toString());
            
            // Execute daily breakdown for settled payments, grouped by payment date.
            // SQLCommands report constants are compile-time strings, so this DAO must
            // be recompiled whenever their settled-status predicate changes.
            List<Object[]> dailyRows = em.createNativeQuery(SQLCommands.REPORT_DAILY_PAID_NATIVE)
                    .setParameter(1, start)
                    .setParameter(2, end)
                    .getResultList();
            for (Object[] row : dailyRows) {
                int tickets = number(row[1]).intValue();
                int paid = number(row[2]).intValue();
                BigDecimal revenue = decimal(row[3]);
                report.byDay.add(new ReportRow(String.valueOf(row[0]), tickets, revenue));
                report.paid += paid;
                report.grossEarnings = report.grossEarnings.add(revenue);
            }

            // Execute monthly breakdown grouping blocks spanning periods correctly
            List<Object[]> monthlyRows = em.createNativeQuery(SQLCommands.REPORT_MONTHLY_PAID_NATIVE)
                    .setParameter(1, start)
                    .setParameter(2, end)
                    .getResultList();
            for (Object[] row : monthlyRows) {
                report.byMonth.add(new ReportRow(String.valueOf(row[0]), number(row[1]).intValue(), decimal(row[2])));
            }

            // Consolidate payment status outcomes calculating served aggregates
            List<Object[]> statusRows = em.createNativeQuery(SQLCommands.REPORT_STATUS_NATIVE)
                    .setParameter(1, start)
                    .setParameter(2, end)
                    .getResultList();
            for (Object[] row : statusRows) {
                String status = row[0] == null ? "" : String.valueOf(row[0]).trim().toLowerCase();
                int count = number(row[1]).intValue();
                report.totalServed += count;
                if ("paid".equals(status) || "verified".equals(status) || "completed".equals(status)
                        || "success".equals(status)) report.paid = count;
                else if ("pending".equals(status) || "collected".equals(status)) report.pending = count;
                else if ("failed".equals(status)) report.failed = count;
                else if ("canceled".equals(status) || "cancelled".equals(status)) report.canceled += count;
                else if ("refunded".equals(status)) report.refunded = count;
                else report.unknownStatus += count;
            }
            if (report.totalServed == 0) {
                report.totalServed = report.paid;
            }

            // Query usage segmented by specific vehicle class distinctions
            List<Object[]> vehicleRows = em.createNativeQuery(SQLCommands.REPORT_VEHICLE_TYPE_NATIVE)
                    .setParameter(1, start)
                    .setParameter(2, end)
                    .getResultList();
            for (Object[] row : vehicleRows) {
                int turns = number(row[1]).intValue();
                report.vehicleTurns += turns;
                report.revenueByVehicleType.add(new NamedReportRow(String.valueOf(row[0]), turns, decimal(row[2])));
            }

            List<Object[]> venueRows = em.createNativeQuery(SQLCommands.REPORT_VENUE_NATIVE)
                    .setParameter(1, start)
                    .setParameter(2, end)
                    .getResultList();
            for (Object[] row : venueRows) {
                report.revenueByVenue.add(new NamedReportRow(String.valueOf(row[0]), number(row[1]).intValue(), decimal(row[2])));
            }

            // Synthesize slot capacity utilizing overlapping timestamp metrics
            Number slotCount = number(em.createNativeQuery(SQLCommands.REPORT_SLOT_COUNT_NATIVE).getSingleResult());
            Number occupiedMinutes = number(em.createNativeQuery(SQLCommands.REPORT_UTILIZATION_NATIVE)
                    .setParameter(1, start).setParameter(2, start)
                    .setParameter(3, end).setParameter(4, end)
                    .setParameter(5, start).setParameter(6, start)
                    .setParameter(7, end).setParameter(8, end)
                    .setParameter(9, start).setParameter(10, end)
                    .getSingleResult());
            long totalMinutes = Math.max(1L, Duration.between(startDate.atStartOfDay(), endDate.plusDays(1).atStartOfDay()).toMinutes());
            BigDecimal denominator = BigDecimal.valueOf(slotCount.longValue()).multiply(BigDecimal.valueOf(totalMinutes));
            if (denominator.compareTo(BigDecimal.ZERO) > 0) {
                report.slotUtilizationRate = BigDecimal.valueOf(occupiedMinutes.longValue())
                        .multiply(new BigDecimal("100"))
                        .divide(denominator, 2, RoundingMode.HALF_UP);
            }
            
            // Format remaining derived analytical values correctly
            report.unpaid = Math.max(0, report.totalServed - report.paid);
            report.avgPerTicket = report.paid == 0 ? BigDecimal.ZERO
                    : report.grossEarnings.divide(BigDecimal.valueOf(report.paid), 2, RoundingMode.HALF_UP);
            return report;
        } finally {
            em.close();
        }
    }

    /**
     * Converts a database object element into a Number type wrapper safely.
     *
     * @param value raw input object
     * @return corresponding Number or numeric zero
     */
    private Number number(Object value) {
        return value instanceof Number ? (Number) value : BigDecimal.ZERO;
    }

    /**
     * Resolves a database scalar element into BigDecimal safely handling conversions.
     *
     * @param value raw input object
     * @return accurate BigDecimal instance or numeric zero
     */
    private BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Number) {
            return new BigDecimal(value.toString());
        }
        return BigDecimal.ZERO;
    }

    /* ── Reporting Data Wrappers ───────────────────────── */

    /** Report payload compiling aggregated summaries designed for ReportController integration. */
    public static final class ReportData {
        public final String startDate;
        public final String endDate;
        public int totalServed;
        public int paid;
        public int unpaid;
        public int pending;
        public int failed;
        public int canceled;
        public int refunded;
        public int unknownStatus;
        public int vehicleTurns;
        public BigDecimal grossEarnings = BigDecimal.ZERO;
        public BigDecimal avgPerTicket = BigDecimal.ZERO;
        public BigDecimal slotUtilizationRate = BigDecimal.ZERO;
        public final List<ReportRow> byDay = new ArrayList<ReportRow>();
        public final List<ReportRow> byMonth = new ArrayList<ReportRow>();
        public final List<NamedReportRow> revenueByVehicleType = new ArrayList<NamedReportRow>();
        public final List<NamedReportRow> revenueByVenue = new ArrayList<NamedReportRow>();

        public ReportData(String startDate, String endDate) {
            this.startDate = startDate;
            this.endDate = endDate;
        }
    }

    /** Represents a simplistic mapping encompassing tickets generating revenue over temporal bounds. */
    public static final class ReportRow {
        public final String label;
        public final int tickets;
        public final BigDecimal revenue;

        public ReportRow(String label, int tickets, BigDecimal revenue) {
            this.label = label;
            this.tickets = tickets;
            this.revenue = revenue;
        }
    }

    /** Represents statistical aggregates grouped according to nominal identifiers rather than temporal frames. */
    public static final class NamedReportRow {
        public final String name;
        public final int turns;
        public final BigDecimal revenue;

        public NamedReportRow(String name, int turns, BigDecimal revenue) {
            this.name = name;
            this.turns = turns;
            this.revenue = revenue;
        }
    }
}
