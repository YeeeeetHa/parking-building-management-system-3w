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
                + "AND status = 'ACTIVE' AND start_date <= GETDATE() AND end_date >= GETDATE()")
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
            cq.select(cq.from(MonthlyPass.class));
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

    /**
     * Automatically transitions any ACTIVE passes whose end_date has elapsed to EXPIRED status.
     */
    public void updateStatusForExpiredPasses() {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            em.createQuery("UPDATE MonthlyPass m SET m.status = 'EXPIRED' WHERE m.status = 'ACTIVE' AND m.endDate < :now")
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
