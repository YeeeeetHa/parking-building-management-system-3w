package dao;

import dto.Floor;
import dto.Parkingarea;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Query;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 * JPA controller for Floor entity. Provides basic CRUD operations and simple
 * integrity checks (prevents deletion if dependent Parkingarea rows exist).
 */
public class FloorJpaController implements Serializable {

    private EntityManagerFactory emf = null;

    public FloorJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public void create(Floor floor) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            em.persist(floor);
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findFloor(floor.getFloorId()) != null) {
                throw new PreexistingEntityException("Floor " + floor + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void edit(Floor floor) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            floor = em.merge(floor);
            em.getTransaction().commit();
        } catch (Exception ex) {
            Integer id = floor.getFloorId();
            if (findFloor(id) == null) {
                throw new NonexistentEntityException("The floor with id " + id + " no longer exists.");
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Deletes a Floor if no Parkingarea references it.
     */
    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Floor floor;
            try {
                floor = em.getReference(Floor.class, id);
                floor.getFloorId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The floor with id " + id + " no longer exists.", enfe);
            }

            // Ensure no Parkingarea references this floor
            Query q = em.createQuery("SELECT a FROM Parkingarea a WHERE a.floorId.floorId = :fid", Parkingarea.class);
            q.setParameter("fid", id);
            List<Parkingarea> areas = q.getResultList();
            if (!areas.isEmpty()) {
                throw new IllegalStateException("Cannot delete floor with id " + id + " while areas are still assigned.");
            }

            em.remove(em.contains(floor) ? floor : em.merge(floor));
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<Floor> findFloorEntities() {
        return findFloorEntities(true, -1, -1);
    }

    public List<Floor> findFloorEntities(int maxResults, int firstResult) {
        return findFloorEntities(false, maxResults, firstResult);
    }

    private List<Floor> findFloorEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Floor.class));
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

    public Floor findFloor(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Floor.class, id);
        } finally {
            em.close();
        }
    }

    public int getFloorCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Floor> rt = cq.from(Floor.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
}
