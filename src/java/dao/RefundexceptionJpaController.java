/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import java.io.Serializable;
import javax.persistence.Query;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import dto.Booking;
import dto.Payment;
import dto.Refundexception;
import dto.Staff;
import dto.Ticket;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;
import utils.ParkingExceptionPolicy;

/**
 *
 * @author Walter Otter
 */
public class RefundexceptionJpaController implements Serializable {

    public RefundexceptionJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Filter payload for the admin refund-exception directory. Null/empty fields are ignored.
     */
    public static class DirectoryFilter {
        public String queryText;
        public String status;
        public String exceptionType;
        public String paymentMethod;
        public String category;
        public String priority;
    }

    /**
     * Counts exceptions matching the directory filter (same predicates as {@link #findDirectoryPage}).
     */
    public int countDirectory(DirectoryFilter filter) {
        EntityManager em = getEntityManager();
        try {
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
        } finally {
            em.close();
        }
    }

    /**
     * Returns one page of exceptions matching the directory filter, newest first.
     * When {@code maxResults} is {@code <= 0}, no row limit is applied (legacy full list).
     */
    public List<Refundexception> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        EntityManager em = getEntityManager();
        try {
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
            Query query = em.createQuery(cq);
            query.setFirstResult(Math.max(0, firstResult));
            if (maxResults > 0) {
                query.setMaxResults(maxResults);
            }
            @SuppressWarnings("unchecked")
            List<Refundexception> results = query.getResultList();
            return results;
        } finally {
            em.close();
        }
    }

    public static DirectoryFilter toFilter(String status, String type, String paymentMethod,
            String category, String priority, String query) {
        DirectoryFilter filter = new DirectoryFilter();
        if (status != null && !status.trim().isEmpty()) {
            filter.status = status.trim();
        }
        if (type != null && !type.trim().isEmpty()) {
            filter.exceptionType = type.trim();
        }
        if (paymentMethod != null && !paymentMethod.trim().isEmpty()) {
            filter.paymentMethod = paymentMethod.trim();
        }
        if (category != null && !category.trim().isEmpty()) {
            filter.category = category.trim();
        }
        if (priority != null && !priority.trim().isEmpty()) {
            filter.priority = priority.trim();
        }
        if (query != null && !query.trim().isEmpty()) {
            filter.queryText = query.trim();
        }
        return filter;
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, Root<Refundexception> root,
            DirectoryFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }

        if (filter.queryText != null && !filter.queryText.trim().isEmpty()) {
            String raw = filter.queryText.trim();
            String pattern = "%" + escapeLike(raw.toLowerCase(Locale.ROOT)) + "%";
            Join<Refundexception, Booking> booking = root.join("bookingId", JoinType.LEFT);
            Expression<String> title = cb.lower(cb.coalesce(root.<String>get("title"), cb.literal("")));
            Expression<String> description = cb.lower(cb.coalesce(root.<String>get("description"), cb.literal("")));
            Expression<String> referenceId = cb.lower(cb.coalesce(root.<String>get("referenceId"), cb.literal("")));
            Expression<String> customerName = cb.lower(cb.coalesce(root.<String>get("customerName"), cb.literal("")));
            Expression<String> customerEmail = cb.lower(cb.coalesce(root.<String>get("customerEmail"), cb.literal("")));
            Expression<String> plate = cb.lower(cb.coalesce(root.<String>get("licensePlate"), cb.literal("")));
            List<Predicate> search = new ArrayList<Predicate>();
            search.add(cb.like(title, pattern, '\\'));
            search.add(cb.like(description, pattern, '\\'));
            search.add(cb.like(referenceId, pattern, '\\'));
            search.add(cb.like(customerName, pattern, '\\'));
            search.add(cb.like(customerEmail, pattern, '\\'));
            search.add(cb.like(plate, pattern, '\\'));
            if (isAllDigits(raw)) {
                try {
                    search.add(cb.equal(booking.get("bookingId"), Integer.valueOf(raw)));
                } catch (NumberFormatException ignored) {
                    // ignore overflow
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

    private void addEqualsIgnoreCase(CriteriaBuilder cb, List<Predicate> predicates,
            Root<Refundexception> root, String field, String expected) {
        if (expected == null || expected.trim().isEmpty()) {
            return;
        }
        predicates.add(cb.equal(
                cb.lower(cb.coalesce(root.<String>get(field), cb.literal(""))),
                expected.trim().toLowerCase(Locale.ROOT)));
    }

    private static boolean isAllDigits(String raw) {
        for (int i = 0; i < raw.length(); i++) {
            if (!Character.isDigit(raw.charAt(i))) return false;
        }
        return true;
    }

    private static String escapeLike(String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /**
     * Finds one refund exception with display relations.
     *
     * @param id the refund exception identifier
     * @return the refund exception, or null
     */
    public Refundexception findById(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Refundexception.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Creates a manual operational exception.
     *
     * @param item the partially populated exception
     * @return new identifier, -1 when booking not found, -2 on duplicate open refund
     */
    public int createOperationalException(Refundexception item) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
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
            em.getTransaction().commit();
            return id != null ? id.intValue() : 0;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Applies a workflow action to one exception.
     *
     * @param id exception identifier
     * @param action workflow action
     * @param note staff note
     * @param handledBy staff identifier
     * @param fineAmount optional fine
     * @param financialReference optional external reference
     * @return action result
     */
    public ActionResult applyAction(int id, String action, String note, Integer handledBy,
            BigDecimal fineAmount, String financialReference) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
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

            boolean isOwnershipConflictApproval = false;
            String newOwnerEmail = null;
            String newOwnerName = null;
            String oldOwnerEmail = null;
            String oldOwnerName = null;
            String vehiclePlate = null;

            boolean isOwnershipConflictRejection = false;
            String rejectNewOwnerEmail = null;
            String rejectNewOwnerName = null;
            String rejectOldOwnerEmail = null;
            String rejectOldOwnerName = null;
            String rejectPlate = null;
            String rejectNote = null;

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
                    isOwnershipConflictRejection = true;
                    rejectNewOwnerEmail = current.getCustomerEmail();
                    rejectNewOwnerName = current.getCustomerName();
                    rejectPlate = current.getLicensePlate();
                    rejectNote = note;

                    if (rejectPlate != null) {
                        String normalizedPlate = utils.InputValidator.normalizePlate(rejectPlate);
                        java.util.List<dto.Vehicle> vehs = em.createNativeQuery(
                            "SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1", dto.Vehicle.class)
                            .setParameter(1, normalizedPlate)
                            .getResultList();
                        if (!vehs.isEmpty()) {
                            dto.Vehicle v = vehs.get(0);
                            dto.Customer oldOwner = v.getCustomerId();
                            if (oldOwner != null) {
                                rejectOldOwnerEmail = oldOwner.getEmail();
                                rejectOldOwnerName = oldOwner.getName();
                            }
                        }
                    }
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

            // Handle Vehicle Ownership dispute resolution
            if ("OWNERSHIP_CONFLICT".equals(current.getExceptionType()) && ("resolved".equals(nextStatus) || "approved".equals(nextStatus))) {
                dto.Customer newOwner = null;
                if (current.getCustomerEmail() != null && !current.getCustomerEmail().trim().isEmpty()) {
                    java.util.List<dto.Customer> custs = em.createQuery("SELECT c FROM Customer c WHERE LOWER(c.email) = LOWER(:email)", dto.Customer.class)
                                              .setParameter("email", current.getCustomerEmail().trim())
                                              .getResultList();
                    if (!custs.isEmpty()) {
                        newOwner = custs.get(0);
                    }
                }
                if (newOwner != null && current.getLicensePlate() != null) {
                    String normalizedPlate = utils.InputValidator.normalizePlate(current.getLicensePlate());
                    java.util.List<dto.Vehicle> vehs = em.createNativeQuery("SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1", dto.Vehicle.class)
                                              .setParameter(1, normalizedPlate)
                                              .getResultList();
                    if (!vehs.isEmpty()) {
                        dto.Vehicle v = vehs.get(0);
                        dto.Customer oldOwner = v.getCustomerId();

                        isOwnershipConflictApproval = true;
                        newOwnerEmail = newOwner.getEmail();
                        newOwnerName = newOwner.getName();
                        if (oldOwner != null) {
                            oldOwnerEmail = oldOwner.getEmail();
                            oldOwnerName = oldOwner.getName();
                        }
                        vehiclePlate = v.getLicensePlate();

                        // Dissociate old vehicle record to preserve its ticket/booking history under the original owner
                        if (oldOwner != null) {
                            v.setCustomerId(null);
                            v.setLicensePlate(v.getLicensePlate() + "_OLD_" + v.getVehicleId());
                            em.merge(v);

                            // Log in old owner's vehicle history that ownership was transferred/removed
                            dto.VehicleOwnershipHistory oldHist = new dto.VehicleOwnershipHistory();
                            oldHist.setVehicle(v);
                            oldHist.setOldCustomer(oldOwner);
                            oldHist.setNewCustomer(null);
                            oldHist.setChangedAt(new Date());
                            oldHist.setNotes("Transferred ownership to new owner via dispute resolution approval of Refundexception ID " + id);
                            em.persist(oldHist);
                        }

                        // Create a brand-new vehicle record for the new owner so history does not carry over
                        dto.Vehicle newVehicle = new dto.Vehicle();
                        newVehicle.setLicensePlate(vehiclePlate);
                        newVehicle.setVehicleTypeId(v.getVehicleTypeId());
                        newVehicle.setCustomerId(newOwner);
                        newVehicle.setCreatedAt(new Date());
                        newVehicle.setModel(v.getModel());
                        newVehicle.setColor(v.getColor());
                        em.persist(newVehicle);
                        
                        dto.VehicleOwnershipHistory hist = new dto.VehicleOwnershipHistory();
                        hist.setVehicle(newVehicle);
                        hist.setOldCustomer(null);
                        hist.setNewCustomer(newOwner);
                        hist.setChangedAt(new Date());
                        hist.setNotes("Claim resolved by manager approval of Refundexception ID " + id);
                        em.persist(hist);

                        // Cancel old owner's active/pending monthly passes for this plate (instead of transferring)
                        if (oldOwner != null) {
                            java.util.List<dto.MonthlyPass> oldPasses = em.createQuery(
                                "SELECT m FROM MonthlyPass m WHERE m.customer.customerId = :cId AND m.status IN ('ACTIVE', 'PENDING_PAYMENT', 'SUSPENDED', 'PENDING_APPROVAL')", 
                                dto.MonthlyPass.class)
                                .setParameter("cId", oldOwner.getCustomerId())
                                .getResultList();
                            
                            for (dto.MonthlyPass pass : oldPasses) {
                                String normPassPlate = utils.InputValidator.normalizePlate(pass.getLicensePlate());
                                if (normPassPlate.equals(normalizedPlate)) {
                                    pass.setStatus("CANCELLED");
                                    pass.setDeactivationReason("Vehicle ownership transferred to another user");
                                    em.merge(pass);
                                }
                            }

                            // Cancel old owner's active/pending bookings for this plate
                            java.util.List<dto.Booking> oldBookings = em.createQuery(
                                "SELECT b FROM Booking b WHERE b.customer.customerId = :cId AND b.status IN ('active', 'confirmed', 'pending-approval', 'needs-review')", 
                                dto.Booking.class)
                                .setParameter("cId", oldOwner.getCustomerId())
                                .getResultList();
                            
                            for (dto.Booking booking : oldBookings) {
                                String normBookingPlate = utils.InputValidator.normalizePlate(booking.getLicensePlate());
                                if (normBookingPlate.equals(normalizedPlate)) {
                                    booking.setStatus("cancelled");
                                    booking.setCancellationReason("Vehicle ownership transferred to another user");
                                    
                                    // Release slot if reserved
                                    if (booking.getSlotId() != null && "reserved".equalsIgnoreCase(booking.getSlotId().getStatus())) {
                                        booking.getSlotId().setStatus("Empty");
                                        em.merge(booking.getSlotId());
                                    }
                                    
                                    // Cancel unused tickets for this booking
                                    em.createQuery(constants.SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                                            .setParameter("bookingId", booking.getBookingId())
                                            .executeUpdate();
                                    
                                    em.merge(booking);
                                }
                            }
                        }


                        // Activate new owner's pending monthly pass
                        em.createNativeQuery("UPDATE Monthly_pass SET status = 'ACTIVE' WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1 AND status = 'PENDING_APPROVAL'")
                          .setParameter(1, normalizedPlate)
                          .executeUpdate();

                        emf.getCache().evict(dto.MonthlyPass.class);
                        emf.getCache().evict(dto.Vehicle.class);
                    }
                }
            }

            // Handle Monthly Pass activation on plate approval
            if ("PLATE_APPROVAL".equals(current.getExceptionType()) && ("resolved".equals(nextStatus) || "approved".equals(nextStatus))) {
                if (current.getLicensePlate() != null) {
                    String cleanPlate = utils.InputValidator.normalizePlate(current.getLicensePlate());
                    em.createNativeQuery("UPDATE Monthly_pass SET status = 'ACTIVE' WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1 AND status = 'PENDING_APPROVAL'")
                      .setParameter(1, cleanPlate)
                      .executeUpdate();
                    emf.getCache().evict(dto.MonthlyPass.class);
                }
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
                // Update Ticket status to REFUNDED if linked
                if (current.getTicketId() != null) {
                    Ticket ticket = em.find(Ticket.class, current.getTicketId().getTicketId());
                    if (ticket != null) {
                        ticket.setStatus("REFUNDED");
                        em.merge(ticket);
                    }
                }

                // Insert a Revenue_adjustment record to log this refund in report metrics
                java.util.List<dto.Revenueadjustment> existingAdjustments = em.createQuery(
                    "SELECT r FROM Revenueadjustment r WHERE r.exceptionId = :exceptionId", dto.Revenueadjustment.class)
                    .setParameter("exceptionId", current.getRefundExceptionId())
                    .getResultList();
                if (existingAdjustments.isEmpty()) {
                    dto.Revenueadjustment adj = new dto.Revenueadjustment();
                    adj.setExceptionId(current.getRefundExceptionId());
                    if (current.getBookingId() != null) {
                        adj.setBookingId(current.getBookingId().getBookingId());
                    }
                    if (current.getPaymentId() != null) {
                        adj.setPaymentId(current.getPaymentId().getPaymentId());
                    }
                    adj.setAdjustmentType("refund");
                    BigDecimal amt = current.getRefundAmount();
                    if (amt == null) {
                        amt = current.getOriginalAmount() != null ? current.getOriginalAmount() : BigDecimal.ZERO;
                    }
                    adj.setAmount(amt.negate());
                    adj.setStatus("posted");
                    adj.setReference(financialReference != null && !financialReference.trim().isEmpty() ? financialReference.trim() : "REF-" + current.getRefundExceptionId());
                    adj.setCreatedAt(new Date());
                    adj.setUpdatedAt(new Date());
                    em.persist(adj);
                }
            }

            em.getTransaction().commit();

            if (isOwnershipConflictApproval) {
                final String finalNewOwnerEmail = newOwnerEmail;
                final String finalNewOwnerName = newOwnerName;
                final String finalOldOwnerEmail = oldOwnerEmail;
                final String finalOldOwnerName = oldOwnerName;
                final String finalVehiclePlate = vehiclePlate;
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            if (finalNewOwnerEmail != null && !finalNewOwnerEmail.trim().isEmpty()) {
                                utils.GmailNotifier.sendVehicleTransferNewOwner(finalNewOwnerEmail, finalNewOwnerName, finalVehiclePlate);
                            }
                            if (finalOldOwnerEmail != null && !finalOldOwnerEmail.trim().isEmpty()) {
                                utils.GmailNotifier.sendVehicleTransferOldOwner(finalOldOwnerEmail, finalOldOwnerName, finalVehiclePlate);
                            }
                        } catch (Exception ex) {
                            java.util.logging.Logger.getLogger(RefundexceptionJpaController.class.getName())
                                .log(java.util.logging.Level.SEVERE, "Error sending vehicle transfer emails", ex);
                        }
                    }
                }).start();
            }

            if (isOwnershipConflictRejection) {
                final String finalRejectNewOwnerEmail = rejectNewOwnerEmail;
                final String finalRejectNewOwnerName = rejectNewOwnerName;
                final String finalRejectOldOwnerEmail = rejectOldOwnerEmail;
                final String finalRejectOldOwnerName = rejectOldOwnerName;
                final String finalRejectPlate = rejectPlate;
                final String finalRejectNote = rejectNote;
                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            if (finalRejectNewOwnerEmail != null && !finalRejectNewOwnerEmail.trim().isEmpty()) {
                                utils.GmailNotifier.sendDisputeSettleRejectedDisputer(finalRejectNewOwnerEmail, finalRejectNewOwnerName, finalRejectPlate, finalRejectNote);
                            }
                            if (finalRejectOldOwnerEmail != null && !finalRejectOldOwnerEmail.trim().isEmpty()) {
                                utils.GmailNotifier.sendDisputeSettleRejectedOriginalOwner(finalRejectOldOwnerEmail, finalRejectOldOwnerName, finalRejectPlate);
                            }
                        } catch (Exception ex) {
                            java.util.logging.Logger.getLogger(RefundexceptionJpaController.class.getName())
                                .log(java.util.logging.Level.SEVERE, "Error sending vehicle dispute rejection emails", ex);
                        }
                    }
                }).start();
            }

            return ActionResult.success(nextStatus, paymentStatus, retryCount);
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Loads booking/payment details for creating a refund exception.
     *
     * @param em active entity manager
     * @param bookingId booking identifier
     * @return snapshot or null
     */
    private BookingSnapshot loadBookingSnapshot(EntityManager em, int bookingId) {
        Booking booking = em.find(Booking.class, bookingId);
        if (booking == null) {
            return null;
        }
        TypedQuery<Ticket> ticketQuery = em.createQuery(
                "SELECT t FROM Ticket t WHERE t.bookingId = :bookingId ORDER BY t.ticketId DESC", Ticket.class);
        ticketQuery.setParameter("bookingId", bookingId);
        ticketQuery.setMaxResults(1);
        List<Ticket> tickets = ticketQuery.getResultList();
        Ticket ticket = tickets.isEmpty() ? null : tickets.get(0);
        Payment payment = ticket != null ? ticket.getPayment() : null;
        BookingSnapshot snapshot = new BookingSnapshot();
        snapshot.booking = booking;
        snapshot.ticket = ticket;
        snapshot.payment = payment;
        snapshot.amount = payment != null && payment.getFinalAmount() != null
                ? payment.getFinalAmount() : BigDecimal.ZERO;
        return snapshot;
    }

    /**
     * Copies booking snapshot fields into an exception.
     *
     * @param item exception to hydrate
     * @param snapshot booking snapshot
     */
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

    /**
     * Checks for duplicate open refund exception.
     *
     * @param em active entity manager
     * @param bookingId booking identifier
     * @param paymentId payment identifier
     * @return true when an open exception exists
     */
    private boolean existsOpenException(EntityManager em, Integer bookingId, Integer paymentId) {
        Long count = em.createQuery(
                "SELECT COUNT(r) FROM Refundexception r WHERE "
                + "(r.bookingId.bookingId = :bookingId OR (:paymentId IS NOT NULL AND r.paymentId.paymentId = :paymentId)) "
                + "AND LOWER(r.status) IN ('pending_review','acknowledged','manual_required','processing','on_hold','escalated','failed','approved')",
                Long.class)
                .setParameter("bookingId", bookingId)
                .setParameter("paymentId", paymentId)
                .getSingleResult();
        return count != null && count.longValue() > 0L;
    }

    /**
     * Inserts a refund exception through SQL Server OUTPUT identity.
     *
     * @param em active entity manager
     * @param item refund exception
     * @return generated identifier
     */
    private Integer insertNative(EntityManager em, Refundexception item) {
        Query query = em.createNativeQuery(
                "INSERT INTO dbo.Refund_exception "
                + "(booking_id, ticket_id, payment_id, customer_name, customer_email, license_plate, "
                + "payment_method, original_amount, refund_amount, refund_reason, exception_type, status, retry_count, "
                + "staff_note, created_by, handled_by, exception_category, title, description, reference_type, reference_id, priority) "
                + "OUTPUT INSERTED.refund_exception_id VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
        query.setParameter(1, item.getBookingId() != null ? item.getBookingId().getBookingId() : null);
        query.setParameter(2, item.getTicketId() != null ? item.getTicketId().getTicketId() : null);
        query.setParameter(3, item.getPaymentId() != null ? item.getPaymentId().getPaymentId() : null);
        query.setParameter(4, item.getCustomerName());
        query.setParameter(5, item.getCustomerEmail());
        query.setParameter(6, item.getLicensePlate());
        query.setParameter(7, item.getPaymentMethod());
        query.setParameter(8, defaultAmount(item.getOriginalAmount()));
        query.setParameter(9, defaultAmount(item.getRefundAmount()));
        query.setParameter(10, item.getRefundReason());
        query.setParameter(11, blank(item.getExceptionType()) ? "manual_staff_request" : item.getExceptionType());
        query.setParameter(12, blank(item.getStatus()) ? "pending_review" : item.getStatus());
        query.setParameter(13, Math.max(0, item.getRetryCount()));
        query.setParameter(14, item.getStaffNote());
        query.setParameter(15, item.getCreatedBy() != null ? item.getCreatedBy().getStaffId() : null);
        query.setParameter(16, item.getHandledBy() != null ? item.getHandledBy().getStaffId() : null);
        query.setParameter(17, blank(item.getExceptionCategory()) ? "general" : normalize(item.getExceptionCategory()));
        query.setParameter(18, blank(item.getTitle()) ? "Operational exception" : item.getTitle().trim());
        query.setParameter(19, blank(item.getDescription()) ? item.getRefundReason() : item.getDescription().trim());
        query.setParameter(20, blank(item.getReferenceType()) ? null : normalize(item.getReferenceType()));
        query.setParameter(21, blank(item.getReferenceId()) ? null : item.getReferenceId().trim());
        query.setParameter(22, blank(item.getPriority()) ? "medium" : normalize(item.getPriority()));
        Object result = query.getSingleResult();
        return result instanceof Number ? ((Number) result).intValue() : Integer.valueOf(result.toString());
    }

    /**
     * Determines whether a refund has no captured payment.
     *
     * @param refundWorkflow true for refund workflow
     * @param item refund exception
     * @return true when refund is orphaned
     */
    private boolean isOrphanRefund(boolean refundWorkflow, Refundexception item) {
        return refundWorkflow && ParkingExceptionPolicy.isOrphanRefund(
                item.getPaymentId() != null ? item.getPaymentId().getPaymentId() : null,
                item.getOriginalAmount());
    }

    /**
     * Rolls back and returns orphan conflict.
     *
     * @param em active entity manager
     * @param message conflict message
     * @return action result
     */
    private ActionResult orphanConflict(EntityManager em, String message) {
        em.getTransaction().rollback();
        return ActionResult.conflict(message);
    }

    /**
     * Rolls back and returns status conflict.
     *
     * @param em active entity manager
     * @param status current status
     * @return action result
     */
    private ActionResult conflict(EntityManager em, String status) {
        em.getTransaction().rollback();
        return ActionResult.conflict("Action is not allowed while status is " + status + ".");
    }

    /**
     * Checks whether a value is one of the allowed options.
     *
     * @param value value to test
     * @param allowed allowed options
     * @return true when allowed
     */
    private boolean oneOf(String value, String... allowed) {
        for (String item : allowed) {
            if (item.equals(value)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Normalizes a string.
     *
     * @param value raw value
     * @return normalized lower-case value
     */
    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase();
    }

    /**
     * Checks blank text.
     *
     * @param value raw value
     * @return true when blank
     */
    private boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    /**
     * Defaults null amount to zero.
     *
     * @param amount raw amount
     * @return non-null amount
     */
    private BigDecimal defaultAmount(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    /** Booking snapshot for exception creation. */
    private static final class BookingSnapshot {
        Booking booking;
        Ticket ticket;
        Payment payment;
        BigDecimal amount;
    }

    /** Result for exception workflow actions. */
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
