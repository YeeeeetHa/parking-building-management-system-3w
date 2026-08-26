/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Slothold;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 *
 * @author Walter Otter
 */
public class SlotholdJpaController implements Serializable {

    public SlotholdJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public void create(Slothold slothold) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            em.persist(slothold);
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findSlothold(slothold.getSlotHoldId()) != null) {
                throw new PreexistingEntityException("Slothold " + slothold + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void edit(Slothold slothold) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            slothold = em.merge(slothold);
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = slothold.getSlotHoldId();
                if (findSlothold(id) == null) {
                    throw new NonexistentEntityException("The slothold with id " + id + " no longer exists.");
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
            Slothold slothold;
            try {
                slothold = em.getReference(Slothold.class, id);
                slothold.getSlotHoldId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The slothold with id " + id + " no longer exists.", enfe);
            }
            em.remove(slothold);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<Slothold> findSlotholdEntities() {
        return findSlotholdEntities(true, -1, -1);
    }

    public List<Slothold> findSlotholdEntities(int maxResults, int firstResult) {
        return findSlotholdEntities(false, maxResults, firstResult);
    }

    private List<Slothold> findSlotholdEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Slothold.class));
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

    public Slothold findSlothold(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Slothold.class, id);
        } finally {
            em.close();
        }
    }

    public int getSlotholdCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Slothold> rt = cq.from(Slothold.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Expires active slot holds.
     *
     * @return number of expired holds
     */
    public int expireSlotHolds() {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            int count = em.createNativeQuery(
                    "UPDATE dbo.Slot_hold SET status = 'expired', release_reason = 'hold expired' "
                    + "WHERE LOWER(LTRIM(RTRIM(status))) = 'active' AND hold_until <= GETDATE()")
                    .executeUpdate();
            em.getTransaction().commit();
            return count;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Acquires a temporary slot hold.
     *
     * @param slotId slot id
     * @param arrivalTime arrival time
     * @param departureTime departure time
     * @param holdToken hold token
     * @param holdMinutes TTL minutes
     * @return hold result
     */
    public SlotHoldResult acquireSlotHold(int slotId, Date arrivalTime, Date departureTime,
            String holdToken, int holdMinutes) {
        EntityManager em = getEntityManager();
        try {
            int bufferMinutes = 5;
            try {
                String bufStr = utils.JpaFactory.getSystemConfigController().getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
                if (bufStr != null && !bufStr.trim().isEmpty()) {
                    bufferMinutes = Math.max(0, Integer.parseInt(bufStr.trim()));
                }
            } catch (Exception ignored) {}

            em.getTransaction().begin();
            expireSlotHoldsInTx(em);
            em.createNativeQuery(
                    "UPDATE dbo.Slot_hold SET status = 'released', release_reason = 'reselected slot', "
                    + "hold_until = CASE WHEN hold_until > GETDATE() THEN GETDATE() ELSE hold_until END "
                    + "WHERE hold_token = ? AND LOWER(LTRIM(RTRIM(status))) = 'active'")
                    .setParameter(1, holdToken)
                    .executeUpdate();
            List rows = em.createNativeQuery(
                    "INSERT INTO dbo.Slot_hold (slot_id, hold_token, arrival_time, departure_time, hold_until, status) "
                    + "OUTPUT INSERTED.slot_hold_id, INSERTED.hold_until "
                    + "SELECT ?, ?, ?, ?, DATEADD(minute, ?, GETDATE()), 'active' "
                    + "WHERE NOT EXISTS (SELECT 1 FROM dbo.Booking b WITH (UPDLOCK, HOLDLOCK) WHERE b.slot_id = ? "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND b.target_time < DATEADD(minute, ?, ?) AND DATEADD(minute, -?, ?) < COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time))) "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Slot_hold h WHERE h.slot_id = ? "
                    + "AND LOWER(LTRIM(RTRIM(h.status))) = 'active' AND h.hold_until > GETDATE() "
                    + "AND h.arrival_time < DATEADD(minute, ?, ?) AND DATEADD(minute, -?, ?) < h.departure_time) "
                    + "AND EXISTS (SELECT 1 FROM dbo.Parking_slot ps "
                    + "JOIN dbo.Parking_area pa ON ps.area_id = pa.area_id "
                    + "LEFT JOIN dbo.Floor fl ON pa.floor_id = fl.floor_id "
                    + "LEFT JOIN dbo.Building bd ON fl.building_id = bd.building_id "
                    + "WHERE ps.slot_id = ? "
                    + "AND COALESCE(ps.is_active, 1) = 1 "
                    + "AND LOWER(LTRIM(RTRIM(COALESCE(ps.status, '')))) <> 'removed' "
                    + "AND COALESCE(pa.is_active, 1) = 1 "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(pa.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(fl.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(bd.status, 'ACTIVE')))) = 'ACTIVE')"
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t JOIN dbo.Booking b2 ON t.booking_id = b2.booking_id "
                    + "WHERE b2.slot_id = ? AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED'))")
                    .setParameter(1, slotId)
                    .setParameter(2, holdToken)
                    .setParameter(3, arrivalTime)
                    .setParameter(4, departureTime)
                    .setParameter(5, holdMinutes > 0 ? holdMinutes : 10)
                    .setParameter(6, slotId)
                    .setParameter(7, bufferMinutes)
                    .setParameter(8, departureTime)
                    .setParameter(9, bufferMinutes)
                    .setParameter(10, arrivalTime)
                    .setParameter(11, slotId)
                    .setParameter(12, bufferMinutes)
                    .setParameter(13, departureTime)
                    .setParameter(14, bufferMinutes)
                    .setParameter(15, arrivalTime)
                    .setParameter(16, slotId)
                    .setParameter(17, slotId)
                    .getResultList();
            if (rows.isEmpty()) {
                em.getTransaction().rollback();
                return SlotHoldResult.failure("That slot is no longer available for this time window.");
            }
            Object[] row = (Object[]) rows.get(0);
            em.getTransaction().commit();
            return SlotHoldResult.success(((Number) row[0]).intValue(), row[1] != null ? row[1].toString() : null);
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Renews an active hold.
     *
     * @param holdId hold id
     * @param holdToken hold token
     * @param holdMinutes TTL minutes
     * @return true when renewed
     */
    public boolean renewSlotHold(int holdId, String holdToken, int holdMinutes) {
        return updateHold("UPDATE dbo.Slot_hold SET hold_until = DATEADD(minute, ?, GETDATE()) "
                + "WHERE slot_hold_id = ? AND hold_token = ? AND LOWER(LTRIM(RTRIM(status))) = 'active' "
                + "AND hold_until > GETDATE()", holdMinutes, holdId, holdToken, null);
    }

    /**
     * Releases an active hold.
     *
     * @param holdId hold id
     * @param holdToken hold token
     * @param reason release reason
     * @return true when released
     */
    public boolean releaseSlotHold(int holdId, String holdToken, String reason) {
        return updateHold("UPDATE dbo.Slot_hold SET status = 'released', release_reason = ?, "
                + "hold_until = CASE WHEN hold_until > GETDATE() THEN GETDATE() ELSE hold_until END "
                + "WHERE slot_hold_id = ? AND hold_token = ? AND LOWER(LTRIM(RTRIM(status))) = 'active'",
                null, holdId, holdToken, reason);
    }

    /**
     * Executes a hold update.
     *
     * @param sql update SQL
     * @param minutes optional minutes
     * @param holdId hold id
     * @param holdToken hold token
     * @param reason optional reason
     * @return true when one row updated
     */
    private boolean updateHold(String sql, Integer minutes, int holdId, String holdToken, String reason) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Query query = em.createNativeQuery(sql);
            if (minutes != null) {
                query.setParameter(1, minutes > 0 ? minutes : 10);
                query.setParameter(2, holdId);
                query.setParameter(3, holdToken != null ? holdToken.trim() : "");
            } else {
                query.setParameter(1, reason != null ? reason : "released by client");
                query.setParameter(2, holdId);
                query.setParameter(3, holdToken != null ? holdToken.trim() : "");
            }
            boolean ok = query.executeUpdate() == 1;
            em.getTransaction().commit();
            return ok;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Expires holds in an active transaction.
     *
     * @param em entity manager
     */
    private void expireSlotHoldsInTx(EntityManager em) {
        em.createNativeQuery("UPDATE dbo.Slot_hold SET status = 'expired', release_reason = 'hold expired' "
                + "WHERE LOWER(LTRIM(RTRIM(status))) = 'active' AND hold_until <= GETDATE()")
                .executeUpdate();
    }

    /** Slot hold operation result. */
    public static final class SlotHoldResult {
        private final boolean success;
        private final int holdId;
        private final String holdUntil;
        private final String message;

        private SlotHoldResult(boolean success, int holdId, String holdUntil, String message) {
            this.success = success;
            this.holdId = holdId;
            this.holdUntil = holdUntil;
            this.message = message;
        }

        public boolean isSuccess() { return success; }
        public int getHoldId() { return holdId; }
        public String getHoldUntil() { return holdUntil; }
        public String getMessage() { return message; }

        public static SlotHoldResult success(int holdId, String holdUntil) {
            return new SlotHoldResult(true, holdId, holdUntil, "Slot hold created.");
        }

        public static SlotHoldResult failure(String message) {
            return new SlotHoldResult(false, 0, null, message);
        }
    }
    
}
