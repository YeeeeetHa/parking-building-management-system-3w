/* ── Class Header ───────────────────────── */
/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Revenueadjustment;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;
import constants.SQLCommands;

/**
 * Controller class for managing Revenueadjustment entities via JPA.
 * Responsible for handling all database transactions relating to financial adjustments,
 * enforcing data integrity and connection lifecycle management.
 *
 * @author Walter Otter
 */
public class RevenueadjustmentJpaController implements Serializable {

    public RevenueadjustmentJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    /**
     * Initializes a new EntityManager to interact with the persistence context.
     *
     * @return the newly created EntityManager instance
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Core CRUD Operations ───────────────────────── */

    /**
     * Inserts a new Revenueadjustment record into the database.
     * Wraps the persistence operation in a transaction.
     *
     * @param revenueadjustment the entity to persist
     * @throws PreexistingEntityException if an entity with the same identifier exists
     * @throws Exception if a database operation fails
     */
    public void create(Revenueadjustment revenueadjustment) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            // Start the persistence transaction
            em = getEntityManager();
            em.getTransaction().begin();
            // Store the new entity
            em.persist(revenueadjustment);
            em.getTransaction().commit();
        } catch (Exception ex) {
            // Verify if the issue stems from a duplicate primary key
            if (findRevenueadjustment(revenueadjustment.getAdjustmentId()) != null) {
                throw new PreexistingEntityException("Revenueadjustment " + revenueadjustment + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Modifies an existing Revenueadjustment record.
     * Merges the detached entity changes back into the active database context.
     *
     * @param revenueadjustment the entity bearing the modifications
     * @throws NonexistentEntityException if the entity identifier does not map to a database record
     * @throws Exception if the transaction encounters an error
     */
    public void edit(Revenueadjustment revenueadjustment) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            // Synchronize state with database
            revenueadjustment = em.merge(revenueadjustment);
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Long id = revenueadjustment.getAdjustmentId();
                if (findRevenueadjustment(id) == null) {
                    throw new NonexistentEntityException("The revenueadjustment with id " + id + " no longer exists.");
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
     * Deletes a Revenueadjustment record from the database.
     *
     * @param id the unique identifier of the entity to drop
     * @throws NonexistentEntityException if no record exists for the provided identifier
     */
    public void destroy(Long id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Revenueadjustment revenueadjustment;
            try {
                // Fetch reference before deletion
                revenueadjustment = em.getReference(Revenueadjustment.class, id);
                revenueadjustment.getAdjustmentId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The revenueadjustment with id " + id + " no longer exists.", enfe);
            }
            // Execute deletion
            em.remove(revenueadjustment);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Retrieval Operations ───────────────────────── */

    /**
     * Retrieves every Revenueadjustment entity.
     *
     * @return a complete list of revenue adjustments
     */
    public List<Revenueadjustment> findRevenueadjustmentEntities() {
        return findRevenueadjustmentEntities(true, -1, -1);
    }

    /**
     * Retrieves a bounded subset of Revenueadjustment entities.
     *
     * @param maxResults the limit of records to fetch
     * @param firstResult the starting offset
     * @return the paginated list of revenue adjustments
     */
    public List<Revenueadjustment> findRevenueadjustmentEntities(int maxResults, int firstResult) {
        return findRevenueadjustmentEntities(false, maxResults, firstResult);
    }

    /**
     * Implements the criteria query logic to fetch Revenueadjustment records.
     *
     * @param all boolean flag indicating whether to apply pagination boundaries
     * @param maxResults limit parameter for pagination
     * @param firstResult offset parameter for pagination
     * @return the result set of entities
     */
    private List<Revenueadjustment> findRevenueadjustmentEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            // Construct query utilizing Criteria API
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Revenueadjustment> rt = cq.from(Revenueadjustment.class);
            cq.select(rt);
            cq.orderBy(em.getCriteriaBuilder().desc(rt.get("createdAt")));
            Query q = em.createQuery(cq);
            if (!all) {
                // Apply bounds
                q.setMaxResults(maxResults);
                q.setFirstResult(firstResult);
            }
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Looks up a distinct Revenueadjustment via its primary identifier.
     *
     * @param id the search identifier
     * @return the found entity, or null if the entity is missing
     */
    public Revenueadjustment findRevenueadjustment(Long id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Revenueadjustment.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Computes the total quantity of Revenueadjustment records in the database.
     * Evaluates a count statement.
     *
     * @return the total row count
     */
    public int getRevenueadjustmentCount() {
        EntityManager em = getEntityManager();
        try {
            // Build the count criteria
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Revenueadjustment> rt = cq.from(Revenueadjustment.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /* ── Staff Dashboard Queries ───────────────────────── */

    /**
     * Returns the sum of amounts for all posted revenue adjustments.
     * Executes the SQL query defined in SQLCommands.STAFF_DASHBOARD_TOTAL_POSTED_ADJUSTMENTS.
     *
     * @return the total posted adjustment amount as BigDecimal, or zero
     */
    public BigDecimal getTotalPostedRevenue() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(constants.SQLCommands.STAFF_DASHBOARD_TOTAL_POSTED_ADJUSTMENTS, BigDecimal.class)
                .getSingleResult();
        } finally {
            em.close();
        }
    }

    /**
     * Returns a summary array encompassing the total amount and count for posted adjustments within the specified date range.
     * Evaluates the query mapped by SQLCommands.STAFF_DASHBOARD_TODAY_ADJUSTMENT_STATS.
     *
     * @param todayStart    the start of the target date (inclusive)
     * @param tomorrowStart the start of the next day (exclusive)
     * @return an Object array containing totalAmount at index 0 and count at index 1
     */
    public Object[] getTodayPostedStats(Date todayStart, Date tomorrowStart) {
        EntityManager em = getEntityManager();
        try {
            // Apply parameters to the statistics query
            List<Object[]> rows = em.createQuery(constants.SQLCommands.STAFF_DASHBOARD_TODAY_ADJUSTMENT_STATS, Object[].class)
                .setParameter("todayStart", todayStart)
                .setParameter("tomorrowStart", tomorrowStart)
                .getResultList();
            if (rows.isEmpty()) {
                // Ensure safe fallback values are emitted on empty result sets
                return new Object[] { java.math.BigDecimal.ZERO, 0L };
            }
            return rows.get(0);
        } finally {
            em.close();
        }
    }
}
