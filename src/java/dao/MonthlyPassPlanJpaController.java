/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dto.MonthlyPassPlan;
import java.io.Serializable;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Query;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 * JPA controller for managing {@link MonthlyPassPlan} entity persistence.
 * Handles database CRUD operations and querying of monthly pass pricing tiers.
 */
public class MonthlyPassPlanJpaController implements Serializable {

    private EntityManagerFactory emf = null;

    public MonthlyPassPlanJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Persists a new monthly pass plan to the database.
     *
     * @param plan entity instance to create
     */
    public void create(MonthlyPassPlan plan) {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            em.persist(plan);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing monthly pass plan.
     *
     * @param plan entity instance with modified data
     * @throws NonexistentEntityException if the plan does not exist in the database
     */
    public void edit(MonthlyPassPlan plan) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            plan = em.merge(plan);
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = plan.getPlanId();
                if (findMonthlyPassPlan(id) == null) {
                    throw new NonexistentEntityException("The monthly pass plan with id " + id + " no longer exists.");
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
     * Removes a monthly pass plan from the database by its ID.
     *
     * @param id primary key ID of the plan
     * @throws NonexistentEntityException if the plan does not exist
     */
    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            MonthlyPassPlan plan;
            try {
                plan = em.getReference(MonthlyPassPlan.class, id);
                plan.getPlanId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The monthly pass plan with id " + id + " no longer exists.", enfe);
            }
            em.remove(plan);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<MonthlyPassPlan> findMonthlyPassPlanEntities() {
        return findMonthlyPassPlanEntities(true, -1, -1);
    }

    public List<MonthlyPassPlan> findMonthlyPassPlanEntities(int maxResults, int firstResult) {
        return findMonthlyPassPlanEntities(false, maxResults, firstResult);
    }

    private List<MonthlyPassPlan> findMonthlyPassPlanEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(MonthlyPassPlan.class));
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

    public MonthlyPassPlan findMonthlyPassPlan(Integer id) {
        if (id == null) return null;
        EntityManager em = getEntityManager();
        try {
            return em.find(MonthlyPassPlan.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Retrieves all active monthly pass plans available for customer subscription.
     *
     * @return list of active plans
     */
    public List<MonthlyPassPlan> findActivePlans() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery("SELECT p FROM MonthlyPassPlan p WHERE p.isActive = true", MonthlyPassPlan.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public int getMonthlyPassPlanCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<MonthlyPassPlan> rt = cq.from(MonthlyPassPlan.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
}
