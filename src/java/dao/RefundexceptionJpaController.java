/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import java.io.Serializable;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaQuery;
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

    public void create(Refundexception refundexception) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Booking bookingId = refundexception.getBookingId();
            if (bookingId != null) {
                bookingId = em.getReference(bookingId.getClass(), bookingId.getBookingId());
                refundexception.setBookingId(bookingId);
            }
            Payment paymentId = refundexception.getPaymentId();
            if (paymentId != null) {
                paymentId = em.getReference(paymentId.getClass(), paymentId.getPaymentId());
                refundexception.setPaymentId(paymentId);
            }
            Staff createdBy = refundexception.getCreatedBy();
            if (createdBy != null) {
                createdBy = em.getReference(createdBy.getClass(), createdBy.getStaffId());
                refundexception.setCreatedBy(createdBy);
            }
            Staff handledBy = refundexception.getHandledBy();
            if (handledBy != null) {
                handledBy = em.getReference(handledBy.getClass(), handledBy.getStaffId());
                refundexception.setHandledBy(handledBy);
            }
            Ticket ticketId = refundexception.getTicketId();
            if (ticketId != null) {
                ticketId = em.getReference(ticketId.getClass(), ticketId.getTicketId());
                refundexception.setTicketId(ticketId);
            }
            em.persist(refundexception);
            if (bookingId != null) {
                bookingId.getRefundexceptionList().add(refundexception);
                bookingId = em.merge(bookingId);
            }
            if (paymentId != null) {
                paymentId.getRefundexceptionList().add(refundexception);
                paymentId = em.merge(paymentId);
            }
            if (createdBy != null) {
                createdBy.getRefundexceptionList().add(refundexception);
                createdBy = em.merge(createdBy);
            }
            if (handledBy != null) {
                handledBy.getRefundexceptionList().add(refundexception);
                handledBy = em.merge(handledBy);
            }
            if (ticketId != null) {
                ticketId.getRefundexceptionList().add(refundexception);
                ticketId = em.merge(ticketId);
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findRefundexception(refundexception.getRefundExceptionId()) != null) {
                throw new PreexistingEntityException("Refundexception " + refundexception + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void edit(Refundexception refundexception) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Refundexception persistentRefundexception = em.find(Refundexception.class, refundexception.getRefundExceptionId());
            Booking bookingIdOld = persistentRefundexception.getBookingId();
            Booking bookingIdNew = refundexception.getBookingId();
            Payment paymentIdOld = persistentRefundexception.getPaymentId();
            Payment paymentIdNew = refundexception.getPaymentId();
            Staff createdByOld = persistentRefundexception.getCreatedBy();
            Staff createdByNew = refundexception.getCreatedBy();
            Staff handledByOld = persistentRefundexception.getHandledBy();
            Staff handledByNew = refundexception.getHandledBy();
            Ticket ticketIdOld = persistentRefundexception.getTicketId();
            Ticket ticketIdNew = refundexception.getTicketId();
            if (bookingIdNew != null) {
                bookingIdNew = em.getReference(bookingIdNew.getClass(), bookingIdNew.getBookingId());
                refundexception.setBookingId(bookingIdNew);
            }
            if (paymentIdNew != null) {
                paymentIdNew = em.getReference(paymentIdNew.getClass(), paymentIdNew.getPaymentId());
                refundexception.setPaymentId(paymentIdNew);
            }
            if (createdByNew != null) {
                createdByNew = em.getReference(createdByNew.getClass(), createdByNew.getStaffId());
                refundexception.setCreatedBy(createdByNew);
            }
            if (handledByNew != null) {
                handledByNew = em.getReference(handledByNew.getClass(), handledByNew.getStaffId());
                refundexception.setHandledBy(handledByNew);
            }
            if (ticketIdNew != null) {
                ticketIdNew = em.getReference(ticketIdNew.getClass(), ticketIdNew.getTicketId());
                refundexception.setTicketId(ticketIdNew);
            }
            refundexception = em.merge(refundexception);
            if (bookingIdOld != null && !bookingIdOld.equals(bookingIdNew)) {
                bookingIdOld.getRefundexceptionList().remove(refundexception);
                bookingIdOld = em.merge(bookingIdOld);
            }
            if (bookingIdNew != null && !bookingIdNew.equals(bookingIdOld)) {
                bookingIdNew.getRefundexceptionList().add(refundexception);
                bookingIdNew = em.merge(bookingIdNew);
            }
            if (paymentIdOld != null && !paymentIdOld.equals(paymentIdNew)) {
                paymentIdOld.getRefundexceptionList().remove(refundexception);
                paymentIdOld = em.merge(paymentIdOld);
            }
            if (paymentIdNew != null && !paymentIdNew.equals(paymentIdOld)) {
                paymentIdNew.getRefundexceptionList().add(refundexception);
                paymentIdNew = em.merge(paymentIdNew);
            }
            if (createdByOld != null && !createdByOld.equals(createdByNew)) {
                createdByOld.getRefundexceptionList().remove(refundexception);
                createdByOld = em.merge(createdByOld);
            }
            if (createdByNew != null && !createdByNew.equals(createdByOld)) {
                createdByNew.getRefundexceptionList().add(refundexception);
                createdByNew = em.merge(createdByNew);
            }
            if (handledByOld != null && !handledByOld.equals(handledByNew)) {
                handledByOld.getRefundexceptionList().remove(refundexception);
                handledByOld = em.merge(handledByOld);
            }
            if (handledByNew != null && !handledByNew.equals(handledByOld)) {
                handledByNew.getRefundexceptionList().add(refundexception);
                handledByNew = em.merge(handledByNew);
            }
            if (ticketIdOld != null && !ticketIdOld.equals(ticketIdNew)) {
                ticketIdOld.getRefundexceptionList().remove(refundexception);
                ticketIdOld = em.merge(ticketIdOld);
            }
            if (ticketIdNew != null && !ticketIdNew.equals(ticketIdOld)) {
                ticketIdNew.getRefundexceptionList().add(refundexception);
                ticketIdNew = em.merge(ticketIdNew);
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = refundexception.getRefundExceptionId();
                if (findRefundexception(id) == null) {
                    throw new NonexistentEntityException("The refundexception with id " + id + " no longer exists.");
                }
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Refundexception refundexception;
            try {
                refundexception = em.getReference(Refundexception.class, id);
                refundexception.getRefundExceptionId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The refundexception with id " + id + " no longer exists.", enfe);
            }
            Booking bookingId = refundexception.getBookingId();
            if (bookingId != null) {
                bookingId.getRefundexceptionList().remove(refundexception);
                bookingId = em.merge(bookingId);
            }
            Payment paymentId = refundexception.getPaymentId();
            if (paymentId != null) {
                paymentId.getRefundexceptionList().remove(refundexception);
                paymentId = em.merge(paymentId);
            }
            Staff createdBy = refundexception.getCreatedBy();
            if (createdBy != null) {
                createdBy.getRefundexceptionList().remove(refundexception);
                createdBy = em.merge(createdBy);
            }
            Staff handledBy = refundexception.getHandledBy();
            if (handledBy != null) {
                handledBy.getRefundexceptionList().remove(refundexception);
                handledBy = em.merge(handledBy);
            }
            Ticket ticketId = refundexception.getTicketId();
            if (ticketId != null) {
                ticketId.getRefundexceptionList().remove(refundexception);
                ticketId = em.merge(ticketId);
            }
            em.remove(refundexception);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<Refundexception> findRefundexceptionEntities() {
        return findRefundexceptionEntities(true, -1, -1);
    }

    public List<Refundexception> findRefundexceptionEntities(int maxResults, int firstResult) {
        return findRefundexceptionEntities(false, maxResults, firstResult);
    }

    private List<Refundexception> findRefundexceptionEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Refundexception.class));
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

    public Refundexception findRefundexception(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Refundexception.class, id);
        } finally {
            em.close();
        }
    }

    public int getRefundexceptionCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Refundexception> rt = cq.from(Refundexception.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Lists refund exceptions and applies request filters.
     *
     * @param status optional status
     * @param type optional exception type
     * @param paymentMethod optional payment method
     * @param category optional category
     * @param priority optional priority
     * @param query optional search text
     * @return matching refund exceptions
     */
    public List<Refundexception> list(String status, String type, String paymentMethod,
            String category, String priority, String query) {
        EntityManager em = getEntityManager();
        try {
            List<Refundexception> rows = em.createQuery(constants.SQLCommands.REFUND_EXCEPTION_LIST,
                    Refundexception.class).getResultList();
            List<Refundexception> filtered = new ArrayList<Refundexception>();
            for (Refundexception item : rows) {
                if (!matches(status, item.getStatus()) || !matches(type, item.getExceptionType())
                        || !matches(paymentMethod, item.getPaymentMethod())
                        || !matches(category, item.getExceptionCategory())
                        || !matches(priority, item.getPriority())
                        || !matchesSearch(query, item)) {
                    continue;
                }
                filtered.add(item);
            }
            return filtered;
        } finally {
            em.close();
        }
    }

    /**
     * Finds one refund exception with display relations.
     *
     * @param id the refund exception identifier
     * @return the refund exception, or null
     */
    public Refundexception findById(Integer id) {
        return findRefundexception(id);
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
            BookingSnapshot snapshot = null;
            if (item.getBookingId() != null) {
                snapshot = loadBookingSnapshot(em, item.getBookingId().getBookingId());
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

            if ("approve".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "escalated", "failed")) return conflict(em, currentStatus);
                if (isOrphanRefund(refundWorkflow, current)) return orphanConflict(em, "Refund cannot be approved because no captured payment exists.");
                nextStatus = "approved";
                if (refundWorkflow) paymentStatus = "refund_pending";
            } else if ("reject".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "escalated", "failed", "on_hold")) return conflict(em, currentStatus);
                nextStatus = "rejected";
                if (refundWorkflow) paymentStatus = "refund_rejected";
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
                if (newOwner == null && current.getCustomerPhone() != null && !current.getCustomerPhone().trim().isEmpty()) {
                    java.util.List<dto.Customer> custs = em.createQuery("SELECT c FROM Customer c WHERE c.phone = :phone", dto.Customer.class)
                                              .setParameter("phone", current.getCustomerPhone().trim())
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
                        dto.Customer oldOwner = null;
                        java.util.List<dto.VehicleOwnershipHistory> histList = em.createQuery(
                            "SELECT h FROM VehicleOwnershipHistory h WHERE h.vehicle.vehicleId = :vId AND h.newCustomer.customerId = :newId ORDER BY h.changedAt DESC", 
                            dto.VehicleOwnershipHistory.class)
                            .setParameter("vId", v.getVehicleId())
                            .setParameter("newId", newOwner.getCustomerId())
                            .getResultList();
                        if (!histList.isEmpty()) {
                            oldOwner = histList.get(0).getOldCustomer();
                        }
                        v.setCustomerId(newOwner);
                        em.merge(v);
                        
                        dto.VehicleOwnershipHistory hist = new dto.VehicleOwnershipHistory();
                        hist.setVehicle(v);
                        hist.setOldCustomer(oldOwner);
                        hist.setNewCustomer(newOwner);
                        hist.setChangedAt(new Date());
                        hist.setNotes("Claim resolved by manager approval of Refundexception ID " + id);
                        em.persist(hist);

                        em.createNativeQuery("UPDATE Booking SET customer_id = ?1 WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?2")
                          .setParameter(1, newOwner.getCustomerId())
                          .setParameter(2, normalizedPlate)
                          .executeUpdate();

                        em.createNativeQuery("UPDATE Monthly_pass SET customer_id = ?1 WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?2")
                          .setParameter(1, newOwner.getCustomerId())
                          .setParameter(2, normalizedPlate)
                          .executeUpdate();
                    }
                }
            }

            if ("OWNERSHIP_CONFLICT".equals(current.getExceptionType()) && "rejected".equals(nextStatus)) {
                if (current.getLicensePlate() != null) {
                    String normalizedPlate = utils.InputValidator.normalizePlate(current.getLicensePlate());
                    java.util.List<dto.Vehicle> vehs = em.createNativeQuery("SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1", dto.Vehicle.class)
                                              .setParameter(1, normalizedPlate)
                                              .getResultList();
                    if (!vehs.isEmpty()) {
                        dto.Vehicle v = vehs.get(0);
                        java.util.List<dto.VehicleOwnershipHistory> histList = em.createQuery(
                            "SELECT h FROM VehicleOwnershipHistory h WHERE h.vehicle.vehicleId = :vId ORDER BY h.changedAt DESC", 
                            dto.VehicleOwnershipHistory.class)
                            .setParameter("vId", v.getVehicleId())
                            .getResultList();
                        if (!histList.isEmpty()) {
                            dto.VehicleOwnershipHistory latest = histList.get(0);
                            if (latest.getNewCustomer() != null && latest.getOldCustomer() != null) {
                                dto.Customer oldOwner = latest.getOldCustomer();
                                v.setCustomerId(oldOwner);
                                em.merge(v);
                                
                                dto.VehicleOwnershipHistory revertHist = new dto.VehicleOwnershipHistory();
                                revertHist.setVehicle(v);
                                revertHist.setOldCustomer(latest.getNewCustomer());
                                revertHist.setNewCustomer(oldOwner);
                                revertHist.setChangedAt(new Date());
                                revertHist.setNotes("Ownership reverted due to rejected dispute " + id);
                                em.persist(revertHist);
                            }
                        }
                    }
                }
            }

            // Handle Monthly Pass activation on plate approval
            if ("PLATE_APPROVAL".equals(current.getExceptionType()) && ("resolved".equals(nextStatus) || "approved".equals(nextStatus))) {
                if (current.getLicensePlate() != null) {
                    String cleanPlate = utils.InputValidator.normalizePlate(current.getLicensePlate());
                    java.util.List<dto.Vehicle> vehs = em.createNativeQuery("SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1", dto.Vehicle.class)
                                              .setParameter(1, cleanPlate)
                                              .getResultList();
                    boolean detailsComplete = !vehs.isEmpty() && 
                                              vehs.get(0).getModel() != null && !vehs.get(0).getModel().trim().isEmpty() &&
                                              vehs.get(0).getColor() != null && !vehs.get(0).getColor().trim().isEmpty();
                    if (detailsComplete) {
                        em.createNativeQuery("UPDATE Monthly_pass SET status = 'ACTIVE' WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1 AND status = 'PENDING_APPROVAL'")
                          .setParameter(1, cleanPlate)
                          .executeUpdate();
                    }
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
            em.getTransaction().commit();
            return ActionResult.success(currentStatus, nextStatus, paymentStatus, retryCount);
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
     * Checks exact string filter matches.
     *
     * @param expected requested value
     * @param actual stored value
     * @return true when matched or unfiltered
     */
    private boolean matches(String expected, String actual) {
        return blank(expected) || expected.trim().equalsIgnoreCase(actual != null ? actual.trim() : "");
    }

    /**
     * Checks search text against display fields.
     *
     * @param query search text
     * @param item refund exception
     * @return true when matched
     */
    private boolean matchesSearch(String query, Refundexception item) {
        if (blank(query)) {
            return true;
        }
        String q = query.trim().toLowerCase();
        return contains(item.getTitle(), q) || contains(item.getDescription(), q)
                || contains(item.getReferenceId(), q) || contains(item.getCustomerName(), q)
                || contains(item.getCustomerPhone(), q) || contains(item.getCustomerEmail(), q)
                || contains(item.getLicensePlate(), q)
                || (item.getBookingId() != null && String.valueOf(item.getBookingId().getBookingId()).contains(q));
    }

    /**
     * Tests a string contains a lower-case needle.
     *
     * @param value source value
     * @param needle lower-case needle
     * @return true when contained
     */
    private boolean contains(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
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
        if (item.getBookingId() == null) item.setBookingId(booking);
        if (item.getTicketId() == null) item.setTicketId(snapshot.ticket);
        if (item.getPaymentId() == null) item.setPaymentId(snapshot.payment);
        if (blank(item.getCustomerName())) item.setCustomerName(booking.getCustomerName());
        if (blank(item.getCustomerPhone())) item.setCustomerPhone(booking.getCustomerPhone());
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
                + "(booking_id, ticket_id, payment_id, customer_name, customer_phone, customer_email, license_plate, "
                + "payment_method, original_amount, refund_amount, refund_reason, exception_type, status, retry_count, "
                + "staff_note, created_by, handled_by, exception_category, title, description, reference_type, reference_id, priority) "
                + "OUTPUT INSERTED.refund_exception_id VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
        query.setParameter(1, item.getBookingId() != null ? item.getBookingId().getBookingId() : null);
        query.setParameter(2, item.getTicketId() != null ? item.getTicketId().getTicketId() : null);
        query.setParameter(3, item.getPaymentId() != null ? item.getPaymentId().getPaymentId() : null);
        query.setParameter(4, item.getCustomerName());
        query.setParameter(5, item.getCustomerPhone());
        query.setParameter(6, item.getCustomerEmail());
        query.setParameter(7, item.getLicensePlate());
        query.setParameter(8, item.getPaymentMethod());
        query.setParameter(9, defaultAmount(item.getOriginalAmount()));
        query.setParameter(10, defaultAmount(item.getRefundAmount()));
        query.setParameter(11, item.getRefundReason());
        query.setParameter(12, blank(item.getExceptionType()) ? "manual_staff_request" : item.getExceptionType());
        query.setParameter(13, blank(item.getStatus()) ? "pending_review" : item.getStatus());
        query.setParameter(14, Math.max(0, item.getRetryCount()));
        query.setParameter(15, item.getStaffNote());
        query.setParameter(16, item.getCreatedBy() != null ? item.getCreatedBy().getStaffId() : null);
        query.setParameter(17, item.getHandledBy() != null ? item.getHandledBy().getStaffId() : null);
        query.setParameter(18, blank(item.getExceptionCategory()) ? "general" : normalize(item.getExceptionCategory()));
        query.setParameter(19, blank(item.getTitle()) ? "Operational exception" : item.getTitle().trim());
        query.setParameter(20, blank(item.getDescription()) ? item.getRefundReason() : item.getDescription().trim());
        query.setParameter(21, blank(item.getReferenceType()) ? null : normalize(item.getReferenceType()));
        query.setParameter(22, blank(item.getReferenceId()) ? null : item.getReferenceId().trim());
        query.setParameter(23, blank(item.getPriority()) ? "medium" : normalize(item.getPriority()));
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
        public final String previousStatus;
        public final String status;
        public final String paymentStatus;
        public final int retryCount;

        private ActionResult(boolean success, int httpStatus, String message, String previousStatus,
                String status, String paymentStatus, int retryCount) {
            this.success = success;
            this.httpStatus = httpStatus;
            this.message = message;
            this.previousStatus = previousStatus;
            this.status = status;
            this.paymentStatus = paymentStatus;
            this.retryCount = retryCount;
        }

        public static ActionResult success(String previous, String status, String paymentStatus, int retryCount) {
            return new ActionResult(true, 200, "Exception updated.", previous, status, paymentStatus, retryCount);
        }

        public static ActionResult notFound() {
            return new ActionResult(false, 404, "Exception not found.", null, null, null, 0);
        }

        public static ActionResult invalid(String message) {
            return new ActionResult(false, 400, message, null, null, null, 0);
        }

        public static ActionResult conflict(String message) {
            return new ActionResult(false, 409, message, null, null, null, 0);
        }
    }

    /**
     * Creates a refund exception record from a cancelled booking for the
     * system-maintenance-cancellation workflow.
     *
     * <p>Looks up the booking, copies relevant customer and payment data,
     * and persists a new {@link Refundexception} with
     * {@code status = "pending_review"} and
     * {@code exceptionType = "system_maintenance_cancellation"}.</p>
     *
     * @param bookingId the cancelled booking identifier
     * @param exceptionType the exception type code
     * @param reason the human-readable reason for the exception
     * @param status the initial status (e.g. "pending_review")
     * @param staffId the staff member who triggered the exception
     */
    public void createFromBooking(Integer bookingId, String exceptionType,
            String reason, String status, Integer staffId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();

            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null) {
                em.getTransaction().rollback();
                return;
            }

            Staff staff = staffId != null ? em.find(Staff.class, staffId) : null;

            Refundexception exception = new Refundexception();
            exception.setBookingId(booking);
            exception.setCustomerName(booking.getCustomerName());
            exception.setCustomerPhone(booking.getCustomerPhone());
            exception.setCustomerEmail(booking.getCustomerEmail());
            exception.setLicensePlate(booking.getLicensePlate());
            exception.setPaymentMethod(booking.getPaymentMethod());
            exception.setOriginalAmount(BigDecimal.ZERO);
            exception.setRefundAmount(BigDecimal.ZERO);
            exception.setRefundReason(reason);
            exception.setExceptionType(exceptionType);
            exception.setStatus(status);
            exception.setRetryCount(0);
            exception.setCreatedAt(new Date());
            exception.setExceptionCategory("maintenance");
            exception.setTitle("System maintenance cancellation for booking #" + bookingId);
            exception.setPriority("normal");
            exception.setCreatedBy(staff);

            em.persist(exception);
            em.getTransaction().commit();
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

}
