package dao;

import constants.SQLCommands;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.OperationalException;
import dto.Payment;
import dto.Paymentmethod;
import dto.Staff;
import dto.Ticket;
import dto.Vehicle;
import dto.VehicleOwnershipHistory;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import utils.GmailNotifier;
import utils.InputValidator;
import utils.ParkingExceptionPolicy;

/**
 * JPA controller for {@link OperationalException}.
 */
public class RefundexceptionJpaController extends BaseJpaDao<OperationalException, Integer> {

    private static final String NORM_PLATE_UPDATE_PASS =
            "UPDATE monthly_pass mp SET status = 'ACTIVE' "
            + "FROM vehicle v "
            + "WHERE mp.vehicle_id = v.vehicle_id "
            + "AND UPPER(REPLACE(REPLACE(REPLACE(BTRIM(v.license_plate), '-', ''), ' ', ''), '.', '')) = ?1 "
            + "AND mp.status = 'PENDING_APPROVAL'";

    public RefundexceptionJpaController(EntityManagerFactory emf) {
        super(emf, OperationalException.class);
    }

    public static class DirectoryFilter {
        public String queryText;
        public String status;
        public String exceptionType;
        public String paymentMethod;
        public String category;
        public String priority;
    }

    public int countDirectory(DirectoryFilter filter) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<OperationalException> root = cq.from(OperationalException.class);
            cq.select(cb.count(root));
            List<Predicate> predicates = directoryPredicates(cb, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        });
    }

    public List<OperationalException> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<OperationalException> cq = cb.createQuery(OperationalException.class);
            Root<OperationalException> root = cq.from(OperationalException.class);
            Join<Object, Object> bookingFetch = (Join<Object, Object>) (Join<?, ?>) root.fetch("booking", JoinType.LEFT);
            bookingFetch.fetch("customer", JoinType.LEFT);
            bookingFetch.fetch("vehicle", JoinType.LEFT);
            Join<Object, Object> ticketFetch = (Join<Object, Object>) (Join<?, ?>) root.fetch("ticket", JoinType.LEFT);
            Join<Object, Object> tVehFetch = (Join<Object, Object>) (Join<?, ?>) ticketFetch.fetch("vehicleId", JoinType.LEFT);
            tVehFetch.fetch("customerId", JoinType.LEFT);
            Join<Object, Object> payFetch = (Join<Object, Object>) (Join<?, ?>) root.fetch("payment", JoinType.LEFT);
            payFetch.fetch("paymentMethodId", JoinType.LEFT);
            root.fetch("createdByStaff", JoinType.LEFT);
            root.fetch("handledByStaff", JoinType.LEFT);
            cq.select(root).distinct(true);
            List<Predicate> predicates = directoryPredicates(cb, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(root.get("createdAt")), cb.desc(root.get("exceptionId")));
            TypedQuery<OperationalException> query = em.createQuery(cq).setFirstResult(Math.max(0, firstResult));
            if (maxResults > 0) {
                query.setMaxResults(maxResults);
            }
            return query.getResultList();
        });
    }

    public static DirectoryFilter toFilter(String status, String type, String paymentMethod,
            String category, String priority, String query) {
        DirectoryFilter filter = new DirectoryFilter();
        if (!blank(status)) filter.status = status.trim();
        if (!blank(type)) filter.exceptionType = type.trim();
        if (!blank(paymentMethod)) filter.paymentMethod = paymentMethod.trim();
        if (!blank(category)) filter.category = category.trim();
        if (!blank(priority)) filter.priority = priority.trim();
        if (!blank(query)) filter.queryText = query.trim();
        return filter;
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, Root<OperationalException> root, DirectoryFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }
        if (!blank(filter.queryText)) {
            String raw = filter.queryText.trim();
            String pattern = "%" + escapeLike(raw.toLowerCase(Locale.ROOT)) + "%";
            Join<OperationalException, Booking> booking = root.join("booking", JoinType.LEFT);
            Join<Booking, Customer> customer = booking.join("customer", JoinType.LEFT);
            Join<Booking, Vehicle> vehicle = booking.join("vehicle", JoinType.LEFT);
            List<Predicate> search = new ArrayList<Predicate>();
            search.add(cb.like(cb.lower(cb.coalesce(root.<String>get("title"), cb.literal(""))), pattern, '\\'));
            search.add(cb.like(cb.lower(cb.coalesce(root.<String>get("description"), cb.literal(""))), pattern, '\\'));
            search.add(cb.like(cb.lower(cb.coalesce(root.<String>get("exceptionType"), cb.literal(""))), pattern, '\\'));
            search.add(cb.like(cb.lower(cb.coalesce(customer.<String>get("name"), cb.literal(""))), pattern, '\\'));
            search.add(cb.like(cb.lower(cb.coalesce(customer.<String>get("email"), cb.literal(""))), pattern, '\\'));
            search.add(cb.like(cb.lower(cb.coalesce(vehicle.<String>get("licensePlate"), cb.literal(""))), pattern, '\\'));
            if (isAllDigits(raw)) {
                try {
                    search.add(cb.equal(booking.get("bookingId"), Integer.valueOf(raw)));
                    search.add(cb.equal(root.get("exceptionId"), Integer.valueOf(raw)));
                } catch (NumberFormatException ignored) {
                }
            }
            predicates.add(cb.or(search.toArray(new Predicate[0])));
        }
        addEqualsIgnoreCase(cb, predicates, root, "status", filter.status);
        addEqualsIgnoreCase(cb, predicates, root, "exceptionType", filter.exceptionType);
        if (!blank(filter.paymentMethod)) {
            Join<OperationalException, Payment> pay = root.join("payment", JoinType.LEFT);
            Join<Payment, Paymentmethod> method = pay.join("paymentMethodId", JoinType.LEFT);
            predicates.add(cb.equal(
                    cb.lower(cb.coalesce(method.<String>get("methodName"), cb.literal(""))),
                    filter.paymentMethod.trim().toLowerCase(Locale.ROOT)));
        }
        addEqualsIgnoreCase(cb, predicates, root, "exceptionCategory", mapCategory(filter.category));
        addEqualsIgnoreCase(cb, predicates, root, "priority", filter.priority);
        return predicates;
    }

    private static void addEqualsIgnoreCase(CriteriaBuilder cb, List<Predicate> predicates,
            Root<OperationalException> root, String field, String expected) {
        if (!blank(expected)) {
            predicates.add(cb.equal(cb.lower(cb.coalesce(root.<String>get(field), cb.literal(""))),
                    expected.trim().toLowerCase(Locale.ROOT)));
        }
    }

    private static boolean isAllDigits(String raw) {
        for (int i = 0; i < raw.length(); i++) {
            if (!Character.isDigit(raw.charAt(i))) return false;
        }
        return true;
    }

    public OperationalException findById(Integer id) {
        return withEm(em -> {
            List<OperationalException> list = em.createQuery(
                    "SELECT r FROM OperationalException r "
                    + "LEFT JOIN FETCH r.booking b LEFT JOIN FETCH b.customer LEFT JOIN FETCH b.vehicle "
                    + "LEFT JOIN FETCH r.ticket t LEFT JOIN FETCH t.vehicleId tv LEFT JOIN FETCH tv.customerId "
                    + "LEFT JOIN FETCH r.payment p LEFT JOIN FETCH p.paymentMethodId "
                    + "LEFT JOIN FETCH r.createdByStaff LEFT JOIN FETCH r.handledByStaff "
                    + "WHERE r.exceptionId = ?1",
                    OperationalException.class)
                    .setParameter(1, id)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        });
    }

    public int createOperationalException(OperationalException item) {
        return inTx(em -> {
            if (item.getBooking() != null && item.getBooking().getBookingId() != null) {
                BookingSnapshot snapshot = loadBookingSnapshot(em, item.getBooking().getBookingId());
                if (snapshot == null) {
                    em.getTransaction().rollback();
                    return -1;
                }
                hydrateFromSnapshot(item, snapshot);
            }
            if ("REFUND".equals(mapCategory(item.getExceptionCategory())) && item.getBooking() != null
                    && existsOpenException(em, item.getBooking().getBookingId(),
                            item.getPayment() != null ? item.getPayment().getPaymentId() : null)) {
                em.getTransaction().rollback();
                return -2;
            }
            Integer id = insertNative(em, item);
            return id != null ? id.intValue() : 0;
        });
    }

    public ActionResult applyAction(int id, String action, String note, Integer handledBy,
            BigDecimal fineAmount, String financialReference) {
        List<Runnable> postCommitEmails = new ArrayList<Runnable>();
        ActionResult result = inTx(em -> {
            OperationalException current = em.find(OperationalException.class, id);
            if (current == null) {
                em.getTransaction().rollback();
                return ActionResult.notFound();
            }
            String currentStatus = normalizeLower(current.getStatus());
            boolean refundWorkflow = "refund".equals(normalizeLower(current.getExceptionCategory()));
            String nextStatus;
            String paymentStatus = null;
            int retryCount = current.getRetryCount() != null ? current.getRetryCount() : 0;

            if ("approve".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "escalated", "failed")) return conflict(em, currentStatus);
                if (isOrphanRefund(refundWorkflow, current)) return orphanConflict(em, "Refund cannot be approved because no captured payment exists.");
                nextStatus = "APPROVED";
                if (refundWorkflow) paymentStatus = "PENDING";
            } else if ("reject".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "escalated", "failed", "on_hold")) return conflict(em, currentStatus);
                nextStatus = "REJECTED";
                if ("OWNERSHIP_CONFLICT".equals(current.getExceptionType())) {
                    scheduleDisputeRejectionEmails(em, current, note, postCommitEmails);
                }
            } else if ("acknowledge".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "escalated")) return conflict(em, currentStatus);
                nextStatus = "ACKNOWLEDGED";
            } else if ("start".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "manual_required", "on_hold", "escalated", "failed")) return conflict(em, currentStatus);
                if (isOrphanRefund(refundWorkflow, current)) return orphanConflict(em, "Refund work cannot start because no captured payment exists.");
                nextStatus = "PROCESSING";
                if (refundWorkflow) paymentStatus = "PENDING";
            } else if ("hold".equals(action)) {
                if (!oneOf(currentStatus, "acknowledged", "processing", "approved", "escalated")) return conflict(em, currentStatus);
                nextStatus = "ON_HOLD";
            } else if ("escalate".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "processing", "on_hold", "failed")) return conflict(em, currentStatus);
                nextStatus = "ESCALATED";
            } else if ("retry".equals(action)) {
                if (!"failed".equals(currentStatus)) return conflict(em, currentStatus);
                if (retryCount >= 3) {
                    em.getTransaction().rollback();
                    return ActionResult.conflict("Retry limit of 3 has been reached.");
                }
                retryCount++;
                nextStatus = "PROCESSING";
            } else if ("resolve".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required")) return conflict(em, currentStatus);
                if (isOrphanRefund(refundWorkflow, current)) return orphanConflict(em, "Refund cannot be resolved because no captured payment exists.");
                nextStatus = "RESOLVED";
                if (refundWorkflow) paymentStatus = "REFUNDED";
            } else if ("fine".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required")) return conflict(em, currentStatus);
                if (fineAmount == null || fineAmount.compareTo(BigDecimal.ZERO) <= 0) {
                    em.getTransaction().rollback();
                    return ActionResult.invalid("A positive fine amount is required.");
                }
                nextStatus = "RESOLVED";
            } else if ("fail".equals(action)) {
                if (!oneOf(currentStatus, "processing", "approved", "escalated", "on_hold")) return conflict(em, currentStatus);
                nextStatus = "FAILED";
            } else if ("cancel".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required")) return conflict(em, currentStatus);
                nextStatus = "CANCELLED";
            } else if ("reopen".equals(action)) {
                if (!oneOf(currentStatus, "resolved", "rejected", "cancelled")) return conflict(em, currentStatus);
                nextStatus = "PENDING_REVIEW";
            } else {
                em.getTransaction().rollback();
                return ActionResult.invalid("Unsupported exception action.");
            }

            current.setStatus(nextStatus);
            current.setRetryCount(retryCount);
            if (!blank(note)) {
                current.setStaffNote(note.trim());
            }
            current.setHandledByStaff(handledBy != null ? em.find(Staff.class, handledBy) : null);
            current.setUpdatedAt(new Date());
            current.setResolvedAt("RESOLVED".equals(nextStatus) ? new Date() : null);

            if ("OWNERSHIP_CONFLICT".equals(current.getExceptionType())
                    && ("RESOLVED".equals(nextStatus) || "APPROVED".equals(nextStatus))) {
                resolveOwnershipConflict(em, id, current, postCommitEmails);
            }
            if ("PLATE_APPROVAL".equals(current.getExceptionType())
                    && ("RESOLVED".equals(nextStatus) || "APPROVED".equals(nextStatus))
                    && current.getLicensePlate() != null) {
                nativeUpdate(em, NORM_PLATE_UPDATE_PASS, InputValidator.normalizePlate(current.getLicensePlate()));
                emf.getCache().evict(MonthlyPass.class);
            }

            if ("REFUNDED".equals(paymentStatus)) {
                recordRefundLedgerEffects(em, current, financialReference);
            } else if ("fine".equals(action) && fineAmount != null && fineAmount.compareTo(BigDecimal.ZERO) > 0) {
                recordFineAdjustmentEffects(em, current, fineAmount, financialReference);
            }
            return ActionResult.success(nextStatus, paymentStatus, retryCount);
        });

        for (Runnable emailTask : postCommitEmails) {
            new Thread(emailTask).start();
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private void scheduleDisputeRejectionEmails(EntityManager em, OperationalException current, String note,
            List<Runnable> postCommitEmails) {
        final String newEmail = current.getCustomerEmail();
        final String newName = current.getCustomerName();
        final String plate = current.getLicensePlate();
        String oldEmail = null;
        String oldName = null;
        if (plate != null) {
            List<Vehicle> vehs = em.createNativeQuery(
                    "SELECT * FROM vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(BTRIM(license_plate), '-', ''), ' ', ''), '.', '')) = ?1",
                    Vehicle.class).setParameter(1, InputValidator.normalizePlate(plate)).getResultList();
            if (!vehs.isEmpty() && vehs.get(0).getCustomerId() != null) {
                oldEmail = vehs.get(0).getCustomerId().getEmail();
                oldName = vehs.get(0).getCustomerId().getName();
            }
        }
        final String finalOldEmail = oldEmail;
        final String finalOldName = oldName;
        postCommitEmails.add(() -> {
            try {
                if (!blank(newEmail)) GmailNotifier.sendDisputeSettleRejectedDisputer(newEmail, newName, plate, note);
                if (!blank(finalOldEmail)) GmailNotifier.sendDisputeSettleRejectedOriginalOwner(finalOldEmail, finalOldName, plate);
            } catch (Exception ex) {
                Logger.getLogger(RefundexceptionJpaController.class.getName())
                        .log(Level.SEVERE, "Error sending vehicle dispute rejection emails", ex);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private void resolveOwnershipConflict(EntityManager em, int id, OperationalException current,
            List<Runnable> postCommitEmails) {
        Customer newOwner = !blank(current.getCustomerEmail())
                ? queryFirst(em, "SELECT c FROM Customer c WHERE LOWER(c.email) = LOWER(?1)",
                        Customer.class, current.getCustomerEmail().trim())
                : null;
        if (newOwner == null || current.getLicensePlate() == null) {
            return;
        }
        String normalizedPlate = InputValidator.normalizePlate(current.getLicensePlate());
        List<Vehicle> vehs = em.createNativeQuery(
                "SELECT * FROM vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(BTRIM(license_plate), '-', ''), ' ', ''), '.', '')) = ?1",
                Vehicle.class).setParameter(1, normalizedPlate).getResultList();
        if (vehs.isEmpty()) {
            return;
        }
        Vehicle v = vehs.get(0);
        Customer oldOwner = v.getCustomerId();
        String vehiclePlate = v.getLicensePlate();

        if (oldOwner != null) {
            v.setCustomerId(null);
            v.setLicensePlate(v.getLicensePlate() + "_OLD_" + v.getVehicleId());
            em.merge(v);

            VehicleOwnershipHistory oldHist = new VehicleOwnershipHistory();
            oldHist.setVehicle(v);
            oldHist.setOldCustomer(oldOwner);
            oldHist.setNewCustomer(null);
            oldHist.setChangedAt(new Date());
            oldHist.setNotes("Transferred ownership to new owner via dispute resolution approval of OperationalException ID " + id);
            em.persist(oldHist);

            for (MonthlyPass pass : queryList(em,
                    "SELECT m FROM MonthlyPass m JOIN FETCH m.vehicle WHERE m.customer.customerId = ?1 "
                    + "AND m.status IN ('ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL')",
                    MonthlyPass.class, oldOwner.getCustomerId())) {
                if (InputValidator.normalizePlate(pass.getLicensePlate()).equals(normalizedPlate)) {
                    pass.setStatus("CANCELLED");
                    pass.setDeactivationReason("Vehicle ownership transferred to another user");
                    em.merge(pass);
                }
            }
            for (Booking booking : queryList(em,
                    "SELECT b FROM Booking b JOIN FETCH b.vehicle WHERE b.customer.customerId = ?1 "
                    + "AND UPPER(b.status) IN ('ACTIVE', 'PENDING_APPROVAL', 'NEEDS_REVIEW', 'PENDING_PAYMENT')",
                    Booking.class, oldOwner.getCustomerId())) {
                if (InputValidator.normalizePlate(booking.getLicensePlate()).equals(normalizedPlate)) {
                    booking.setStatus("CANCELLED");
                    booking.setCancellationReason("Vehicle ownership transferred to another user");
                    em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                            .setParameter("bookingId", booking.getBookingId()).executeUpdate();
                    em.merge(booking);
                }
            }
        }

        Vehicle newVehicle = new Vehicle();
        newVehicle.setLicensePlate(vehiclePlate);
        newVehicle.setVehicleTypeId(v.getVehicleTypeId());
        newVehicle.setCustomerId(newOwner);
        newVehicle.setCreatedAt(new Date());
        newVehicle.setModel(v.getModel());
        newVehicle.setColor(v.getColor());
        em.persist(newVehicle);

        VehicleOwnershipHistory hist = new VehicleOwnershipHistory();
        hist.setVehicle(newVehicle);
        hist.setOldCustomer(null);
        hist.setNewCustomer(newOwner);
        hist.setChangedAt(new Date());
        hist.setNotes("Claim resolved by manager approval of OperationalException ID " + id);
        em.persist(hist);

        nativeUpdate(em, NORM_PLATE_UPDATE_PASS, normalizedPlate);
        emf.getCache().evict(MonthlyPass.class);
        emf.getCache().evict(Vehicle.class);

        final String fNewEmail = newOwner.getEmail();
        final String fNewName = newOwner.getName();
        final String fOldEmail = oldOwner != null ? oldOwner.getEmail() : null;
        final String fOldName = oldOwner != null ? oldOwner.getName() : null;
        postCommitEmails.add(() -> {
            try {
                if (!blank(fNewEmail)) GmailNotifier.sendVehicleTransferNewOwner(fNewEmail, fNewName, vehiclePlate);
                if (!blank(fOldEmail)) GmailNotifier.sendVehicleTransferOldOwner(fOldEmail, fOldName, vehiclePlate);
            } catch (Exception ex) {
                Logger.getLogger(RefundexceptionJpaController.class.getName())
                        .log(Level.SEVERE, "Error sending vehicle transfer emails", ex);
            }
        });
    }

    private void recordRefundLedgerEffects(EntityManager em, OperationalException current, String financialReference) {
        if (current.getTicket() != null) {
            Ticket ticket = em.find(Ticket.class, current.getTicket().getTicketId());
            if (ticket != null && "ACTIVE".equalsIgnoreCase(ticket.getStatus())) {
                ticket.setStatus("CANCELLED");
                em.merge(ticket);
            }
        }
        Payment original = current.getPayment() != null
                ? em.find(Payment.class, current.getPayment().getPaymentId()) : null;
        if (original != null) {
            original.setStatus("REFUNDED");
            em.merge(original);
        }
        List<Payment> existing = queryList(em,
                "SELECT p FROM Payment p WHERE p.exception.exceptionId = ?1 AND p.transactionType = 'REFUND'",
                Payment.class, current.getExceptionId());
        if (existing.isEmpty()) {
            BigDecimal amt = current.getRefundAmount();
            if (amt == null || amt.compareTo(BigDecimal.ZERO) <= 0) {
                amt = current.getOriginalAmount() != null ? current.getOriginalAmount() : BigDecimal.ZERO;
            }
            Paymentmethod method = original != null && original.getPaymentMethodId() != null
                    ? original.getPaymentMethodId() : resolveDefaultMethod(em, "VNPay");
            Payment refundPay = new Payment();
            if (original != null) {
                refundPay.setParentPayment(original);
            } else if (current.getBooking() != null) {
                refundPay.setBooking(current.getBooking());
            } else if (current.getTicket() != null) {
                refundPay.setTicket(current.getTicket());
            } else {
                return;
            }
            refundPay.setException(current);
            refundPay.setPaymentMethodId(method);
            refundPay.setRevenueSource("REFUND");
            refundPay.setTransactionType("REFUND");
            refundPay.setBaseFee(amt);
            refundPay.setStatus("REFUNDED");
            refundPay.setPaymentTime(new Date());
            refundPay.setNote(!blank(financialReference) ? financialReference.trim() : "REF-" + current.getExceptionId());
            em.persist(refundPay);
        }
    }

    private void recordFineAdjustmentEffects(EntityManager em, OperationalException current,
            BigDecimal fineAmount, String financialReference) {
        Payment original = current.getPayment() != null
                ? em.find(Payment.class, current.getPayment().getPaymentId()) : null;
        if (original == null && current.getBooking() == null && current.getTicket() == null) {
            return;
        }
        Payment adj = new Payment();
        if (original != null) {
            adj.setParentPayment(original);
            adj.setPaymentMethodId(original.getPaymentMethodId());
        } else {
            if (current.getBooking() != null) {
                adj.setBooking(current.getBooking());
            } else {
                adj.setTicket(current.getTicket());
            }
            adj.setPaymentMethodId(resolveDefaultMethod(em, "Cash"));
        }
        adj.setException(current);
        adj.setRevenueSource("ADJUSTMENT");
        adj.setTransactionType("FINE_ADJUSTMENT");
        adj.setBaseFee(fineAmount);
        adj.setStatus("VERIFIED");
        adj.setPaymentTime(new Date());
        adj.setNote(!blank(financialReference) ? financialReference.trim() : "FINE-" + current.getExceptionId());
        em.persist(adj);
    }

    private Paymentmethod resolveDefaultMethod(EntityManager em, String name) {
        Integer id = toNullableInt(nativeScalar(em, SQLCommands.PAYMENT_METHOD_ID_BY_NAME_NATIVE, name));
        if (id == null) {
            id = toInt(nativeScalar(em, SQLCommands.PAYMENT_INSERT_METHOD_NATIVE, name));
        }
        return em.getReference(Paymentmethod.class, id);
    }

    private BookingSnapshot loadBookingSnapshot(EntityManager em, int bookingId) {
        Booking booking = em.find(Booking.class, bookingId);
        if (booking == null) return null;
        Ticket ticket = queryFirst(em, "SELECT t FROM Ticket t WHERE t.booking.bookingId = ?1 ORDER BY t.ticketId DESC",
                Ticket.class, bookingId);
        Payment payment = ticket != null ? ticket.getPayment() : null;
        if (payment == null) {
            payment = queryFirst(em,
                    "SELECT p FROM Payment p WHERE p.booking.bookingId = ?1 AND p.transactionType = 'CHARGE' ORDER BY p.paymentId DESC",
                    Payment.class, bookingId);
        }
        BookingSnapshot snapshot = new BookingSnapshot();
        snapshot.booking = booking;
        snapshot.ticket = ticket;
        snapshot.payment = payment;
        snapshot.amount = payment != null && payment.getNetAmount() != null ? payment.getNetAmount() : BigDecimal.ZERO;
        return snapshot;
    }

    private void hydrateFromSnapshot(OperationalException item, BookingSnapshot snapshot) {
        Booking booking = snapshot.booking;
        if (item.getTicket() == null) item.setTicket(snapshot.ticket);
        if (item.getPayment() == null) item.setPayment(snapshot.payment);
        if (blank(item.getCustomerName())) item.setCustomerName(booking.getCustomerName());
        if (blank(item.getCustomerEmail())) item.setCustomerEmail(booking.getCustomerEmail());
        if (blank(item.getLicensePlate())) item.setLicensePlate(booking.getLicensePlate());
        if (blank(item.getPaymentMethod())) item.setPaymentMethod(booking.getPaymentMethod());
        if (item.getOriginalAmount() == null) item.setOriginalAmount(snapshot.amount);
        if (item.getRefundAmount() == null && "REFUND".equals(mapCategory(item.getExceptionCategory()))) {
            item.setRefundAmount(snapshot.amount);
        }
    }

    private boolean existsOpenException(EntityManager em, Integer bookingId, Integer paymentId) {
        Long count = querySingle(em,
                "SELECT COUNT(r) FROM OperationalException r WHERE "
                + "(r.booking.bookingId = ?1 OR (?2 IS NOT NULL AND r.payment.paymentId = ?3)) "
                + "AND UPPER(r.status) IN ('PENDING_REVIEW','ACKNOWLEDGED','MANUAL_REQUIRED','PROCESSING','ON_HOLD','ESCALATED','FAILED','APPROVED')",
                Long.class, bookingId, paymentId, paymentId);
        return count != null && count.longValue() > 0L;
    }

    private Integer insertNative(EntityManager em, OperationalException item) {
        Object result = nativeScalar(em,
                "INSERT INTO operational_exception "
                + "(booking_id, ticket_id, payment_id, exception_category, exception_type, title, description, "
                + "original_amount, refund_amount, refund_reason, priority, status, retry_count, staff_note, "
                + "created_by_staff_id, handled_by_staff_id, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, LOCALTIMESTAMP(0), LOCALTIMESTAMP(0)) "
                + "RETURNING exception_id",
                item.getBooking() != null ? item.getBooking().getBookingId() : null,
                item.getTicket() != null ? item.getTicket().getTicketId() : null,
                item.getPayment() != null ? item.getPayment().getPaymentId() : null,
                mapCategory(item.getExceptionCategory()),
                blank(item.getExceptionType()) ? "MANUAL_STAFF_REQUEST" : item.getExceptionType().trim(),
                blank(item.getTitle()) ? "Operational exception" : item.getTitle().trim(),
                blank(item.getDescription()) ? item.getRefundReason() : item.getDescription().trim(),
                defaultAmount(item.getOriginalAmount()),
                defaultAmount(item.getRefundAmount()),
                item.getRefundReason(),
                mapPriority(item.getPriority()),
                mapStatus(item.getStatus()),
                Math.max(0, item.getRetryCount() != null ? item.getRetryCount() : 0),
                item.getStaffNote(),
                item.getCreatedByStaff() != null ? item.getCreatedByStaff().getStaffId() : null,
                item.getHandledByStaff() != null ? item.getHandledByStaff().getStaffId() : null);
        return toNullableInt(result);
    }

    private static String mapCategory(String raw) {
        if (blank(raw)) return "OTHER";
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if ("REFUND".equals(norm) || "PARKING_EDGE".equals(norm) || "DAMAGE".equals(norm) || "OTHER".equals(norm)) {
            return norm;
        }
        return "OTHER";
    }

    private static String mapPriority(String raw) {
        if (blank(raw)) return "MEDIUM";
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if ("LOW".equals(norm) || "MEDIUM".equals(norm) || "HIGH".equals(norm) || "CRITICAL".equals(norm)) {
            return norm;
        }
        return "MEDIUM";
    }

    private static String mapStatus(String raw) {
        if (blank(raw)) return "PENDING_REVIEW";
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if (oneOf(norm, "PENDING_REVIEW", "ACKNOWLEDGED", "APPROVED", "PROCESSING", "ON_HOLD",
                "ESCALATED", "FAILED", "MANUAL_REQUIRED", "RESOLVED", "REJECTED", "CANCELLED")) {
            return norm;
        }
        return "PENDING_REVIEW";
    }

    private static boolean isOrphanRefund(boolean refundWorkflow, OperationalException item) {
        return refundWorkflow && ParkingExceptionPolicy.isOrphanRefund(
                item.getPayment() != null ? item.getPayment().getPaymentId() : null,
                item.getOriginalAmount());
    }

    private static ActionResult orphanConflict(EntityManager em, String message) {
        em.getTransaction().rollback();
        return ActionResult.conflict(message);
    }

    private static ActionResult conflict(EntityManager em, String status) {
        em.getTransaction().rollback();
        return ActionResult.conflict("Action is not allowed while status is " + status + ".");
    }

    private static boolean oneOf(String value, String... allowed) {
        for (String item : allowed) {
            if (item.equals(value)) return true;
        }
        return false;
    }

    private static String normalizeLower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static BigDecimal defaultAmount(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private static final class BookingSnapshot {
        Booking booking;
        Ticket ticket;
        Payment payment;
        BigDecimal amount;
    }

    public static final class ActionResult {
        public final boolean success;
        public final int httpStatus;
        public final String message;
        public final String status;
        public final String paymentStatus;
        public final int retryCount;

        private ActionResult(boolean success, int httpStatus, String message,
                String status, String paymentStatus, int retryCount) {
            this.success = success;
            this.httpStatus = httpStatus;
            this.message = message;
            this.status = status;
            this.paymentStatus = paymentStatus;
            this.retryCount = retryCount;
        }

        public static ActionResult success(String status, String paymentStatus, int retryCount) {
            return new ActionResult(true, 200, "Exception updated.", status, paymentStatus, retryCount);
        }

        public static ActionResult notFound() {
            return new ActionResult(false, 404, "Exception not found.", null, null, 0);
        }

        public static ActionResult invalid(String message) {
            return new ActionResult(false, 400, message, null, null, 0);
        }

        public static ActionResult conflict(String message) {
            return new ActionResult(false, 409, message, null, null, 0);
        }
    }
}
