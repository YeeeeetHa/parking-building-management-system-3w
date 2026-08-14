/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dto.MonthlyPass;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Query;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 * JPA controller for managing {@link MonthlyPass} entity persistence.
 * Handles subscription CRUD, verification of active passes by license plate or pass code, and expiration checks.
 */
public class MonthlyPassJpaController implements Serializable {

    private EntityManagerFactory emf = null;

    public MonthlyPassJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Persists a new monthly pass subscription to the database.
     *
     * @param pass entity instance to create
     */
    public void create(MonthlyPass pass) {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            em.persist(pass);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Atomically verifies absence of an active pass for the vehicle plate within a locked database transaction before persisting the new pass.
     * Prevents race conditions from simultaneous subscription purchase requests on the same vehicle.
     *
     * @param pass entity instance to create
     * @return true if pass was successfully created, false if an active subscription already exists for this vehicle plate
     */
    public synchronized boolean createIfNotActive(MonthlyPass pass) {
        if (pass == null || pass.getLicensePlate() == null) return false;
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            String cleanPlate = pass.getLicensePlate().trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
            List rows = em.createNativeQuery(
                "SELECT TOP 1 pass_id FROM dbo.Monthly_pass WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(license_plate)),'-',''),' ',''),'.','')) = ? "
                + "AND status IN ('ACTIVE','SUSPENDED','PENDING_PAYMENT') AND end_date >= GETDATE()")
                .setParameter(1, cleanPlate)
                .getResultList();
            if (!rows.isEmpty()) {
                em.getTransaction().rollback();
                return false;
            }
            em.persist(pass);
            em.getTransaction().commit();
            return true;
        } catch (Exception ex) {
            if (em != null && em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing monthly pass record (e.g., status modifications or deactivations).
     *
     * @param pass entity instance with modified data
     * @throws NonexistentEntityException if the pass no longer exists
     */
    public void edit(MonthlyPass pass) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            pass = em.merge(pass);
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = pass.getPassId();
                if (findMonthlyPass(id) == null) {
                    throw new NonexistentEntityException("The monthly pass with id " + id + " no longer exists.");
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
     * Deletes a monthly pass record by ID.
     *
     * @param id primary key of the pass
     * @throws NonexistentEntityException if not found
     */
    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            MonthlyPass pass;
            try {
                pass = em.getReference(MonthlyPass.class, id);
                pass.getPassId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The monthly pass with id " + id + " no longer exists.", enfe);
            }
            em.remove(pass);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<MonthlyPass> findMonthlyPassEntities() {
        return findMonthlyPassEntities(true, -1, -1);
    }

    public List<MonthlyPass> findMonthlyPassEntities(int maxResults, int firstResult) {
        return findMonthlyPassEntities(false, maxResults, firstResult);
    }

    private List<MonthlyPass> findMonthlyPassEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<MonthlyPass> rt = cq.from(MonthlyPass.class);
            cq.select(rt);
            cq.orderBy(em.getCriteriaBuilder().desc(rt.get("createdAt")));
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

    public MonthlyPass findMonthlyPass(Integer id) {
        if (id == null) return null;
        EntityManager em = getEntityManager();
        try {
            return em.find(MonthlyPass.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Retrieves all monthly pass records linked to a specific customer account.
     *
     * @param customerId ID of the customer
     * @return list of matching monthly passes
     */
    public List<MonthlyPass> findByCustomerId(Integer customerId) {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery("SELECT m FROM MonthlyPass m WHERE m.customer.customerId = :cId ORDER BY m.createdAt DESC", MonthlyPass.class)
                    .setParameter("cId", customerId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Retrieves an active monthly pass matching a given normalized license plate.
     * Enforces that the pass status is ACTIVE and the current time falls between start and end dates.
     *
     * @param licensePlate uppercase alphanumeric license plate
     * @return active MonthlyPass if valid, or null if unassociated or expired
     */
    public MonthlyPass findActiveByLicensePlate(String licensePlate) {
        if (licensePlate == null || licensePlate.trim().isEmpty()) return null;
        EntityManager em = getEntityManager();
        try {
            String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
            List<MonthlyPass> passes = em.createQuery(
                "SELECT m FROM MonthlyPass m WHERE m.status = 'ACTIVE' "
                + "AND m.startDate <= :now AND m.endDate >= :now ORDER BY m.endDate DESC",
                MonthlyPass.class)
                .setParameter("now", new Date())
                .getResultList();
            for (MonthlyPass pass : passes) {
                String storedPlate = pass.getLicensePlate() == null ? ""
                        : pass.getLicensePlate().trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
                if (cleanPlate.equals(storedPlate)) return pass;
            }
            return null;
        } finally {
            em.close();
        }
    }

    /**
     * Finds a monthly pass by its unique alphanumeric code (e.g., MP-2026-XXXX).
     *
     * @param passCode pass code string
     * @return matching MonthlyPass or null
     */
    public MonthlyPass findByPassCode(String passCode) {
        if (passCode == null) return null;
        EntityManager em = getEntityManager();
        try {
            List<MonthlyPass> list = em.createQuery("SELECT m FROM MonthlyPass m WHERE m.passCode = :code", MonthlyPass.class)
                    .setParameter("code", passCode.trim())
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    /** Finds a pass awaiting a VNPay callback by its immutable transaction reference. */
    public MonthlyPass findByVnpayTxnRef(String txnRef) {
        if (txnRef == null || txnRef.trim().isEmpty()) return null;
        EntityManager em = getEntityManager();
        try {
            List<MonthlyPass> rows = em.createQuery(
                    "SELECT m FROM MonthlyPass m WHERE m.vnpayTxnRef = :ref", MonthlyPass.class)
                    .setParameter("ref", txnRef.trim()).setMaxResults(1).getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
    }

    /** Atomically activates a pending pass only when VNPay returned the snapshotted amount. */
    public boolean settleVnpay(String txnRef, java.math.BigDecimal returnedAmount) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT pass_id,price_paid,status FROM dbo.Monthly_pass WITH (UPDLOCK,HOLDLOCK) WHERE vnpay_txn_ref=?")
                    .setParameter(1, txnRef).getResultList();
            if (rows.isEmpty()) { em.getTransaction().rollback(); return false; }
            Object[] row = rows.get(0);
            java.math.BigDecimal expected = new java.math.BigDecimal(row[1].toString());
            String status = row[2] == null ? "" : row[2].toString();
            if (expected.compareTo(returnedAmount) != 0 || (!"PENDING_PAYMENT".equalsIgnoreCase(status)
                    && !"ACTIVE".equalsIgnoreCase(status))) {
                em.getTransaction().rollback();
                return false;
            }
            if ("PENDING_PAYMENT".equalsIgnoreCase(status)) {
                String plate = (String) em.createNativeQuery("SELECT license_plate FROM dbo.Monthly_pass WHERE pass_id=?")
                        .setParameter(1, row[0]).getSingleResult();
                boolean approved = service.VehicleService.getInstance().isPlateApproved(plate);
                boolean detailsComplete = false;
                List<dto.Vehicle> vehs = em.createNativeQuery("SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1", dto.Vehicle.class)
                        .setParameter(1, plate.trim().toUpperCase().replaceAll("[^A-Z0-9]", ""))
                        .getResultList();
                if (!vehs.isEmpty()) {
                    dto.Vehicle v = vehs.get(0);
                    detailsComplete = v.getModel() != null && !v.getModel().trim().isEmpty() &&
                                      v.getColor() != null && !v.getColor().trim().isEmpty();
                }
                String targetStatus = (detailsComplete && approved) ? "ACTIVE" : "PENDING_APPROVAL";
                em.createNativeQuery("UPDATE dbo.Monthly_pass SET status=?,total_paid=price_paid WHERE pass_id=?")
                        .setParameter(1, targetStatus)
                        .setParameter(2, row[0]).executeUpdate();
            }
            em.getTransaction().commit();
            
            // Invalidate L2 cache so subsequent JPQL queries reflect the new status
            if (emf != null) emf.getCache().evict(MonthlyPass.class, row[0]);
            
            return true;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    public void failPendingVnpay(String txnRef) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("UPDATE dbo.Monthly_pass SET status='CANCELLED',deactivation_reason=? "
                    + "WHERE vnpay_txn_ref=? AND status='PENDING_PAYMENT'")
                    .setParameter(1, "VNPay payment was not completed").setParameter(2, txnRef).executeUpdate();
            em.getTransaction().commit();
        } finally {
            em.close();
        }
    }

    /** Creates a durable pending renewal without extending the pass yet. */
    public boolean createPendingVnpayRenewal(Integer passId, String txnRef,
            java.math.BigDecimal price, Integer paymentMethodId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT end_date,status FROM dbo.Monthly_pass WITH (UPDLOCK,HOLDLOCK) WHERE pass_id=?")
                    .setParameter(1, passId).getResultList();
            String passStatus = rows.isEmpty() ? "" : String.valueOf(rows.get(0)[1]);
            if (rows.isEmpty() || "CANCELLED".equalsIgnoreCase(passStatus)
                    || "PENDING_PAYMENT".equalsIgnoreCase(passStatus)) {
                em.getTransaction().rollback();
                return false;
            }
            Number pending = (Number) em.createNativeQuery(
                    "SELECT COUNT(*) FROM dbo.Monthly_pass_renewal WITH (UPDLOCK,HOLDLOCK) "
                    + "WHERE pass_id=? AND status='PENDING'")
                    .setParameter(1, passId).getSingleResult();
            if (pending.intValue() > 0) {
                em.getTransaction().rollback();
                return false;
            }
            Date previousEnd = (Date) rows.get(0)[0];
            long base = previousEnd != null && previousEnd.after(new Date())
                    ? previousEnd.getTime() : System.currentTimeMillis();
            Date newEnd = new Date(base + 30L * 86400_000L);
            em.createNativeQuery("INSERT INTO dbo.Monthly_pass_renewal "
                    + "(pass_id,previous_end_date,new_end_date,price_snapshot,payment_method_id,"
                    + "revenue_source,status,vnpay_txn_ref) VALUES (?,?,?,?,?,'MONTHLY_PASS','PENDING',?)")
                    .setParameter(1, passId)
                    .setParameter(2, previousEnd != null ? previousEnd : new Date(base))
                    .setParameter(3, newEnd).setParameter(4, price)
                    .setParameter(5, paymentMethodId).setParameter(6, txnRef).executeUpdate();
            em.getTransaction().commit();
            return true;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    /** Settles one sandbox renewal exactly once and then extends the pass. */
    public boolean settleVnpayRenewal(String txnRef, java.math.BigDecimal returnedAmount) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT renewal_id,pass_id,new_end_date,price_snapshot,status,payment_method_id "
                    + "FROM dbo.Monthly_pass_renewal WITH (UPDLOCK,HOLDLOCK) WHERE vnpay_txn_ref=?")
                    .setParameter(1, txnRef).getResultList();
            if (rows.isEmpty()) { em.getTransaction().rollback(); return false; }
            Object[] row = rows.get(0);
            java.math.BigDecimal expected = new java.math.BigDecimal(row[3].toString());
            String renewalStatus = String.valueOf(row[4]);
            if (expected.compareTo(returnedAmount) != 0) {
                em.getTransaction().rollback();
                return false;
            }
            if ("VERIFIED".equalsIgnoreCase(renewalStatus)) {
                em.getTransaction().commit();
                return true;
            }
            if (!"PENDING".equalsIgnoreCase(renewalStatus)) {
                em.getTransaction().rollback();
                return false;
            }
            em.createNativeQuery("UPDATE dbo.Monthly_pass SET end_date=?,status='ACTIVE',"
                    + "last_renewal_price=?,total_paid=COALESCE(NULLIF(total_paid,0),price_paid)+?,"
                    + "renewal_count=renewal_count+1,last_renewed_at=GETDATE(),payment_method_id=? WHERE pass_id=?")
                    .setParameter(1, row[2]).setParameter(2, expected).setParameter(3, expected)
                    .setParameter(4, row[5]).setParameter(5, row[1]).executeUpdate();
            em.createNativeQuery("UPDATE dbo.Monthly_pass_renewal SET status='VERIFIED' WHERE renewal_id=?")
                    .setParameter(1, row[0]).executeUpdate();
            em.getTransaction().commit();
            
            if (emf != null) emf.getCache().evict(MonthlyPass.class, row[1]);
            
            return true;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    public void createPendingVnpayRenewal(Integer passId, Integer paymentMethodId, java.util.Date previousEnd, java.util.Date newEnd, java.math.BigDecimal price, String txnRef) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("INSERT INTO dbo.Monthly_pass_renewal "
                    + "(pass_id,previous_end_date,new_end_date,price_snapshot,payment_method_id,revenue_source,status,vnpay_txn_ref) "
                    + "VALUES (?,?,?,?,?,'MONTHLY_PASS','PENDING',?)")
                    .setParameter(1, passId).setParameter(2, previousEnd)
                    .setParameter(3, newEnd).setParameter(4, price).setParameter(5, paymentMethodId)
                    .setParameter(6, txnRef).executeUpdate();
            em.getTransaction().commit();
        } finally {
            em.close();
        }
    }

    public void failPendingVnpayRenewal(String txnRef) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery("UPDATE dbo.Monthly_pass_renewal SET status='FAILED' "
                    + "WHERE vnpay_txn_ref=? AND status='PENDING'")
                    .setParameter(1, txnRef).executeUpdate();
            em.getTransaction().commit();
        } finally {
            em.close();
        }
    }

    /**
     * Extends a pass and records an immutable renewal-price snapshot in one
     * transaction. The original purchase price remains unchanged.
     */
    public boolean renew(Integer passId, Integer paymentMethodId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT mp.end_date,mp.status,mpp.monthly_price,mp.payment_method_id "
                    + "FROM dbo.Monthly_pass mp WITH (UPDLOCK,HOLDLOCK) "
                    + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id WHERE mp.pass_id=?")
                    .setParameter(1, passId).getResultList();
            if (rows.isEmpty()) { em.getTransaction().rollback(); return false; }
            Object[] row = rows.get(0);
            String status = row[1] == null ? "" : row[1].toString();
            if ("CANCELLED".equalsIgnoreCase(status)) { em.getTransaction().rollback(); return false; }
            Date previousEnd = (Date) row[0];
            long base = previousEnd != null && previousEnd.after(new Date())
                    ? previousEnd.getTime() : System.currentTimeMillis();
            Date newEnd = new Date(base + 30L * 86400_000L);
            java.math.BigDecimal price = new java.math.BigDecimal(row[2].toString());
            Integer method = paymentMethodId != null ? paymentMethodId
                    : (row[3] == null ? null : ((Number) row[3]).intValue());
            em.createNativeQuery("UPDATE dbo.Monthly_pass SET end_date=?,status='ACTIVE',last_renewal_price=?,"
                    + "total_paid=COALESCE(NULLIF(total_paid,0),price_paid)+?,renewal_count=renewal_count+1,"
                    + "last_renewed_at=GETDATE() WHERE pass_id=?")
                    .setParameter(1, newEnd).setParameter(2, price).setParameter(3, price)
                    .setParameter(4, passId).executeUpdate();
            em.createNativeQuery("INSERT INTO dbo.Monthly_pass_renewal "
                    + "(pass_id,previous_end_date,new_end_date,price_snapshot,payment_method_id,revenue_source,status) "
                    + "VALUES (?,?,?,?,?,'MONTHLY_PASS','VERIFIED')")
                    .setParameter(1, passId).setParameter(2, previousEnd != null ? previousEnd : new Date(base))
                    .setParameter(3, newEnd).setParameter(4, price).setParameter(5, method).executeUpdate();
            em.getTransaction().commit();
            
            if (emf != null) emf.getCache().evict(MonthlyPass.class, passId);
            
            return true;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Automatically transitions any ACTIVE passes whose end_date has elapsed to EXPIRED status.
     */
    public void updateStatusForExpiredPasses() {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            em.createQuery("UPDATE MonthlyPass m SET m.status = 'EXPIRED' WHERE m.status IN ('ACTIVE','SUSPENDED') AND m.endDate < :now")
                    .setParameter("now", new Date())
                    .executeUpdate();
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        } finally {
            em.close();
        }
    }

    public int getMonthlyPassCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<MonthlyPass> rt = cq.from(MonthlyPass.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
}
