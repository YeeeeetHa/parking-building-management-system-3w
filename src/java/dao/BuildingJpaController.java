package dao;

import dto.Building;
import dto.Floor;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import java.io.Serializable;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Query;

/**
 * JPA controller for Building entity. Provides CRUD operations and enforces relational
 * constraints (prevents deletion if floors are still linked to the building).
 */
public class BuildingJpaController implements Serializable {

    private EntityManagerFactory emf = null;

    public BuildingJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /**
     * Persists a new Building entity into the database.
     *
     * @param building The building object to create.
     * @throws Exception if a building with the same ID already exists or database transaction fails.
     */
    public void create(Building building) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            em.persist(building);
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (building.getBuildingId() != null && findBuilding(building.getBuildingId()) != null) {
                throw new PreexistingEntityException("Building " + building + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing Building entity.
     *
     * @param building The modified building entity.
     * @throws NonexistentEntityException if the building ID is not found.
     * @throws Exception for general persistence failures.
     */
    public void edit(Building building) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            building = em.merge(building);
            em.getTransaction().commit();
        } catch (Exception ex) {
            Integer id = building.getBuildingId();
            if (id == null || findBuilding(id) == null) {
                throw new NonexistentEntityException("The building with id " + id + " no longer exists.");
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Deletes a Building by ID if no Floor entities reference it.
     * If floors exist, throws IllegalStateException so caller can recommend deactivation.
     *
     * @param id Primary key of the building to remove.
     * @throws NonexistentEntityException if the building does not exist.
     * @throws IllegalStateException if dependent floors exist.
     */
    public void destroy(Integer id) throws NonexistentEntityException, IllegalStateException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Building building;
            try {
                building = em.getReference(Building.class, id);
                building.getBuildingId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The building with id " + id + " no longer exists.", enfe);
            }

            // Verify no floors are currently assigned to this building
            Query q = em.createQuery("SELECT f FROM Floor f WHERE f.buildingId.buildingId = :bid", Floor.class);
            q.setParameter("bid", id);
            List<Floor> floors = q.getResultList();
            if (!floors.isEmpty()) {
                throw new IllegalStateException("Cannot delete building with id " + id + " because floors are still assigned to it.");
            }

            em.remove(em.contains(building) ? building : em.merge(building));
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Retrieves all Building records.
     *
     * @return List of all buildings.
     */
    public List<Building> findBuildingEntities() {
        return findBuildingEntities(true, -1, -1);
    }

    public List<Building> findBuildingEntities(int maxResults, int firstResult) {
        return findBuildingEntities(false, maxResults, firstResult);
    }

    private List<Building> findBuildingEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            Query q = em.createQuery("SELECT b FROM Building b", Building.class);
            if (!all) {
                q.setMaxResults(maxResults);
                q.setFirstResult(firstResult);
            }
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Finds a single Building entity by primary key.
     *
     * @param id Building ID.
     * @return The matching Building or null if not found.
     */
    public Building findBuilding(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Building.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Finds a Building by its unique alphanumeric code (e.g., "B01").
     *
     * @param code The building code.
     * @return The matching Building or null if not found.
     */
    public Building findBuildingByCode(String code) {
        if (code == null || code.trim().isEmpty()) return null;
        EntityManager em = getEntityManager();
        try {
            Query q = em.createQuery("SELECT b FROM Building b WHERE b.code = :code", Building.class);
            q.setParameter("code", code.trim());
            List<Building> list = q.getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }
}
