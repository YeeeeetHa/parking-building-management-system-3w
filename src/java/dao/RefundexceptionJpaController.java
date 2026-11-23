package dao;

import constants.SQLCommands;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Payment;
import dto.Parkingslot;
import dto.Refundexception;
import dto.Revenueadjustment;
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
 * JPA controller for {@link Refundexception}.
 */
public class RefundexceptionJpaController extends BaseJpaDao<Refundexception, Integer> {

    private static final String NORM_PLATE_UPDATE_PASS =
            "UPDATE Monthly_pass SET status = 'ACTIVE' "
            + "WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1 "
            + "AND status = 'PENDING_APPROVAL'";

    public RefundexceptionJpaController(EntityManagerFactory emf) {
        super(emf, Refundexception.class);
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
            Root<Refundexception> root = cq.from(Refundexception.class);
            cq.select(cb.count(root));
            List<Predicate> predicates = directoryPredicates(cb, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        });
    }

    public List<Refundexception> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Refundexception> cq = cb.createQuery(Refundexception.class);
            Root<Refundexception> root = cq.from(Refundexception.class);
            root.fetch("bookingId", JoinType.LEFT);
            root.fetch("ticketId", JoinType.LEFT);
            root.fetch("paymentId", JoinType.LEFT);
            root.fetch("createdBy", JoinType.LEFT);
            root.fetch("handledBy", JoinType.LEFT);
            cq.select(root).distinct(true);
            List<Predicate> predicates = directoryPredicates(cb, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(root.get("createdAt")), cb.desc(root.get("refundExceptionId")));
            TypedQuery<Refundexception> query = em.createQuery(cq).setFirstResult(Math.max(0, firstResult));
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

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, Root<Refundexception> root, DirectoryFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }
        if (!blank(filter.queryText)) {
            String raw = filter.queryText.trim();
            String pattern = "%" + escapeLike(raw.toLowerCase(Locale.ROOT)) + "%";
            Join<Refundexception, Booking> booking = root.join("bookingId", JoinType.LEFT);
            List<Predicate> search = new ArrayList<Predicate>();
            for (String field : new String[]{"title", "description", "referenceId", "customerName", "customerEmail", "licensePlate"}) {
                Expression<String> expr = cb.lower(cb.coalesce(root.<String>get(field), cb.literal("")));
                search.add(cb.like(expr, pattern, '\\'));
            }
            if (isAllDigits(raw)) {
                try {
                    search.add(cb.equal(booking.get("bookingId"), Integer.valueOf(raw)));
                } catch (NumberFormatException ignored) {
                }
            }
            predicates.add(cb.or(search.toArray(new Predicate[0])));
        }
        addEqualsIgnoreCase(cb, predicates, root, "status", filter.status);
        addEqualsIgnoreCase(cb, predicates, root, "exceptionType", filter.exceptionType);
        addEqualsIgnoreCase(cb, predicates, root, "paymentMethod", filter.paymentMethod);
        addEqualsIgnoreCase(cb, predicates, root, "exceptionCategory", filter.category);
        addEqualsIgnoreCase(cb, predicates, root, "priority", filter.priority);
        return predicates;
    }

    private static void addEqualsIgnoreCase(CriteriaBuilder cb, List<Predicate> predicates,
            Root<Refundexception> root, String field, String expected) {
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

    public Refundexception findById(Integer id) {
        return super.findById(id);
    }

    public int createOperationalException(Refundexception item) {
        return inTx(em -> {
            if (item.getBookingId() != null) {
                BookingSnapshot snapshot = loadBookingSnapshot(em, item.getBookingId().getBookingId());
                if (snapshot == null) {
                    em.getTransaction().rollback();
                    return -1;
                }
                hydrateFromSnapshot(item, snapshot);
            }
            if ("refund".equals(normalize(item.getExceptionCategory())) && item.getBookingId() != null
                    && existsOpenException(em, item.getBookingId().getBookingId(),
                            item.getPaymentId() != null ? item.getPaymentId().getPaymentId() : null)) {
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
            Refundexception current = em.find(Refundexception.class, id);
            if (current == null) {
                em.getTransaction().rollback();
                return ActionResult.notFound();
            }
            String currentStatus = normalize(current.getStatus());
            boolean refundWorkflow = "refund".equals(normalize(current.getExceptionCategory()));
            String nextStatus;
            String paymentStatus = null;
            int retryCount = current.getRetryCount();

            if ("approve".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "escalated", "failed")) return conflict(em, currentStatus);
                if (isOrphanRefund(refundWorkflow, current)) return orphanConflict(em, "Refund cannot be approved because no captured payment exists.");
                nextStatus = "approved";
                if (refundWorkflow) paymentStatus = "refund_pending";
            } else if ("reject".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "escalated", "failed", "on_hold")) return conflict(em, currentStatus);
                nextStatus = "rejected";
                if (refundWorkflow) paymentStatus = "refund_rejected";
                if ("OWNERSHIP_CONFLICT".equals(current.getExceptionType())) {
                    scheduleDisputeRejectionEmails(em, current, note, postCommitEmails);
                }
            } else if ("acknowledge".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "escalated")) return conflict(em, currentStatus);
                nextStatus = "acknowledged";
            } else if ("start".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "manual_required", "on_hold", "escalated", "failed")) return conflict(em, currentStatus);
                if (isOrphanRefund(refundWorkflow, current)) return orphanConflict(em, "Refund work cannot start because no captured payment exists.");
                nextStatus = "processing";
                if (refundWorkflow) paymentStatus = "refund_pending";
            } else if ("hold".equals(action)) {
                if (!oneOf(currentStatus, "acknowledged", "processing", "approved", "escalated")) return conflict(em, currentStatus);
                nextStatus = "on_hold";
            } else if ("escalate".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "processing", "on_hold", "failed")) return conflict(em, currentStatus);
                nextStatus = "escalated";
            } else if ("retry".equals(action)) {
                if (!"failed".equals(currentStatus)) return conflict(em, currentStatus);
                if (retryCount >= 3) {
                    em.getTransaction().rollback();
                    return ActionResult.conflict("Retry limit of 3 has been reached.");
                }
                retryCount++;
                nextStatus = "processing";
                if (refundWorkflow) paymentStatus = "refund_pending";
            } else if ("resolve".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required")) return conflict(em, currentStatus);
                if (isOrphanRefund(refundWorkflow, current)) return orphanConflict(em, "Refund cannot be resolved because no captured payment exists.");
                nextStatus = "resolved";
                if (refundWorkflow) paymentStatus = "refunded";
            } else if ("fine".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required")) return conflict(em, currentStatus);
                if (fineAmount == null || fineAmount.compareTo(BigDecimal.ZERO) <= 0) {
                    em.getTransaction().rollback();
                    return ActionResult.invalid("A positive fine amount is required.");
                }
                nextStatus = "resolved";
            } else if ("fail".equals(action)) {
                if (!oneOf(currentStatus, "processing", "approved", "escalated", "on_hold")) return conflict(em, currentStatus);
                nextStatus = "failed";
                if (refundWorkflow) paymentStatus = "refund_failed";
            } else if ("cancel".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required")) return conflict(em, currentStatus);
                nextStatus = "cancelled";
                if (refundWorkflow) paymentStatus = "refund_rejected";
            } else if ("reopen".equals(action)) {
                if (!oneOf(currentStatus, "resolved", "rejected", "cancelled")) return conflict(em, currentStatus);
                nextStatus = "pending_review";
            } else {
                em.getTransaction().rollback();
                return ActionResult.invalid("Unsupported exception action.");
            }

            current.setStatus(nextStatus);
            current.setRetryCount(retryCount);
            if (!blank(note)) {
                current.setStaffNote(note.trim());
            }
            current.setHandledBy(handledBy != null ? em.find(Staff.class, handledBy) : null);
            current.setUpdatedAt(new Date());
            current.setResolvedAt("resolved".equals(nextStatus) ? new Date() : null);

            if ("OWNERSHIP_CONFLICT".equals(current.getExceptionType())
                    && ("resolved".equals(nextStatus) || "approved".equals(nextStatus))) {
                resolveOwnershipConflict(em, id, current, postCommitEmails);
            }
            if ("PLATE_APPROVAL".equals(current.getExceptionType())
                    && ("resolved".equals(nextStatus) || "approved".equals(nextStatus))
                    && current.getLicensePlate() != null) {
                nativeUpdate(em, NORM_PLATE_UPDATE_PASS, InputValidator.normalizePlate(current.getLicensePlate()));
                emf.getCache().evict(MonthlyPass.class);
            }

            if (current.getPaymentId() != null && paymentStatus != null) {
                Payment payment = em.find(Payment.class, current.getPaymentId().getPaymentId());
                if (payment == null) {
                    em.getTransaction().rollback();
                    return ActionResult.conflict("Linked payment could not be updated.");
                }
                payment.setStatus(paymentStatus);
            }

            if ("refunded".equals(paymentStatus)) {
                recordRefundLedgerEffects(em, current, financialReference);
            }
            return ActionResult.success(nextStatus, paymentStatus, retryCount);
        });

        for (Runnable emailTask : postCommitEmails) {
            new Thread(emailTask).start();
        }
        return result;
    }

    @SuppressWarnings("unchecked")
    private void scheduleDisputeRejectionEmails(EntityManager em, Refundexception current, String note,
            List<Runnable> postCommitEmails) {
        final String newEmail = current.getCustomerEmail();
        final String newName = current.getCustomerName();
        final String plate = current.getLicensePlate();
        String oldEmail = null;
        String oldName = null;
        if (plate != null) {
            List<Vehicle> vehs = em.createNativeQuery(
                    "SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1",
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
    private void resolveOwnershipConflict(EntityManager em, int id, Refundexception current,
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
                "SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1",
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
            oldHist.setNotes("Transferred ownership to new owner via dispute resolution approval of Refundexception ID " + id);
            em.persist(oldHist);

            for (MonthlyPass pass : queryList(em,
                    "SELECT m FROM MonthlyPass m WHERE m.customer.customerId = ?1 "
                    + "AND m.status IN ('ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL')",
                    MonthlyPass.class, oldOwner.getCustomerId())) {
                if (InputValidator.normalizePlate(pass.getLicensePlate()).equals(normalizedPlate)) {
                    pass.setStatus("CANCELLED");
                    pass.setDeactivationReason("Vehicle ownership transferred to another user");
                    em.merge(pass);
                }
            }
            for (Booking booking : queryList(em,
                    "SELECT b FROM Booking b WHERE b.customer.customerId = ?1 "
                    + "AND b.status IN ('active', 'confirmed', 'pending-approval', 'needs-review')",
                    Booking.class, oldOwner.getCustomerId())) {
                if (InputValidator.normalizePlate(booking.getLicensePlate()).equals(normalizedPlate)) {
                    booking.setStatus("cancelled");
                    booking.setCancellationReason("Vehicle ownership transferred to another user");
                    Parkingslot slot = booking.getSlotId();
                    if (slot != null && "reserved".equalsIgnoreCase(slot.getStatus())) {
                        slot.setStatus("Empty");
                        em.merge(slot);
                    }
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
        hist.setNotes("Claim resolved by manager approval of Refundexception ID " + id);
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

    private void recordRefundLedgerEffects(EntityManager em, Refundexception current, String financialReference) {
        if (current.getTicketId() != null) {
            Ticket ticket = em.find(Ticket.class, current.getTicketId().getTicketId());
            if (ticket != null) {
                ticket.setStatus("REFUNDED");
                em.merge(ticket);
            }
        }
        List<Revenueadjustment> existing = queryList(em,
                "SELECT r FROM Revenueadjustment r WHERE r.exceptionId = ?1",
                Revenueadjustment.class, current.getRefundExceptionId());
        if (existing.isEmpty()) {
            Revenueadjustment adj = new Revenueadjustment();
            adj.setExceptionId(current.getRefundExceptionId());
            if (current.getBookingId() != null) adj.setBookingId(current.getBookingId().getBookingId());
            if (current.getPaymentId() != null) adj.setPaymentId(current.getPaymentId().getPaymentId());
            adj.setAdjustmentType("refund");
            BigDecimal amt = current.getRefundAmount();
            if (amt == null) {
                amt = current.getOriginalAmount() != null ? current.getOriginalAmount() : BigDecimal.ZERO;
            }
            adj.setAmount(amt.negate());
            adj.setStatus("posted");
            adj.setReference(!blank(financialReference) ? financialReference.trim() : "REF-" + current.getRefundExceptionId());
            adj.setCreatedAt(new Date());
            adj.setUpdatedAt(new Date());
            em.persist(adj);
        }
    }

    private BookingSnapshot loadBookingSnapshot(EntityManager em, int bookingId) {
        Booking booking = em.find(Booking.class, bookingId);
        if (booking == null) return null;
        Ticket ticket = queryFirst(em, "SELECT t FROM Ticket t WHERE t.bookingId = ?1 ORDER BY t.ticketId DESC",
                Ticket.class, bookingId);
        Payment payment = ticket != null ? ticket.getPayment() : null;
        BookingSnapshot snapshot = new BookingSnapshot();
        snapshot.booking = booking;
        snapshot.ticket = ticket;
        snapshot.payment = payment;
        snapshot.amount = payment != null && payment.getFinalAmount() != null ? payment.getFinalAmount() : BigDecimal.ZERO;
        return snapshot;
    }

    private void hydrateFromSnapshot(Refundexception item, BookingSnapshot snapshot) {
        Booking booking = snapshot.booking;
        if (item.getTicketId() == null) item.setTicketId(snapshot.ticket);
        if (item.getPaymentId() == null) item.setPaymentId(snapshot.payment);
        if (blank(item.getCustomerName())) item.setCustomerName(booking.getCustomerName());
        if (blank(item.getCustomerEmail())) item.setCustomerEmail(booking.getCustomerEmail());
        if (blank(item.getLicensePlate())) item.setLicensePlate(booking.getLicensePlate());
        if (blank(item.getPaymentMethod())) item.setPaymentMethod(booking.getPaymentMethod());
        if (item.getOriginalAmount() == null) item.setOriginalAmount(snapshot.amount);
        if (item.getRefundAmount() == null && "refund".equals(normalize(item.getExceptionCategory()))) {
            item.setRefundAmount(snapshot.amount);
        }
        if (blank(item.getReferenceType())) item.setReferenceType("booking");
        if (blank(item.getReferenceId())) item.setReferenceId(String.valueOf(booking.getBookingId()));
    }

    private boolean existsOpenException(EntityManager em, Integer bookingId, Integer paymentId) {
        Long count = querySingle(em,
                "SELECT COUNT(r) FROM Refundexception r WHERE "
                + "(r.bookingId.bookingId = ?1 OR (?2 IS NOT NULL AND r.paymentId.paymentId = ?3)) "
                + "AND LOWER(r.status) IN ('pending_review','acknowledged','manual_required','processing','on_hold','escalated','failed','approved')",
                Long.class, bookingId, paymentId, paymentId);
        return count != null && count.longValue() > 0L;
    }

    private Integer insertNative(EntityManager em, Refundexception item) {
        Object result = nativeScalar(em,
                "INSERT INTO dbo.Refund_exception "
                + "(booking_id, ticket_id, payment_id, customer_name, customer_email, license_plate, "
                + "payment_method, original_amount, refund_amount, refund_reason, exception_type, status, retry_count, "
                + "staff_note, created_by, handled_by, exception_category, title, description, reference_type, reference_id, priority) "
                + "OUTPUT INSERTED.refund_exception_id VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                item.getBookingId() != null ? item.getBookingId().getBookingId() : null,
                item.getTicketId() != null ? item.getTicketId().getTicketId() : null,
                item.getPaymentId() != null ? item.getPaymentId().getPaymentId() : null,
                item.getCustomerName(), item.getCustomerEmail(), item.getLicensePlate(), item.getPaymentMethod(),
                defaultAmount(item.getOriginalAmount()), defaultAmount(item.getRefundAmount()),
                item.getRefundReason(),
                blank(item.getExceptionType()) ? "manual_staff_request" : item.getExceptionType(),
                blank(item.getStatus()) ? "pending_review" : item.getStatus(),
                Math.max(0, item.getRetryCount()),
                item.getStaffNote(),
                item.getCreatedBy() != null ? item.getCreatedBy().getStaffId() : null,
                item.getHandledBy() != null ? item.getHandledBy().getStaffId() : null,
                blank(item.getExceptionCategory()) ? "general" : normalize(item.getExceptionCategory()),
                blank(item.getTitle()) ? "Operational exception" : item.getTitle().trim(),
                blank(item.getDescription()) ? item.getRefundReason() : item.getDescription().trim(),
                blank(item.getReferenceType()) ? null : normalize(item.getReferenceType()),
                blank(item.getReferenceId()) ? null : item.getReferenceId().trim(),
                blank(item.getPriority()) ? "medium" : normalize(item.getPriority()));
        return toNullableInt(result);
    }

    private static boolean isOrphanRefund(boolean refundWorkflow, Refundexception item) {
        return refundWorkflow && ParkingExceptionPolicy.isOrphanRefund(
                item.getPaymentId() != null ? item.getPaymentId().getPaymentId() : null,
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

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase();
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
