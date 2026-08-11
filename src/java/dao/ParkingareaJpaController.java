package dao;

import dao.exceptions.IllegalOrphanException;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Parkingarea;
import dto.Parkingslot;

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
 * JPA controller for managing {@link Parkingarea} entity persistence.
 * Handles database CRUD operations and manages entity relationships with associated {@link Parkingslot} entities,
 * enforcing relational integrity constraints.
 */
public class ParkingareaJpaController implements Serializable {

    /* ── Persistence & Initialization ───────────────────────────────────────── */

    private EntityManagerFactory emf = null;

    /**
     * Constructs controller with the specified {@link EntityManagerFactory}.
     *
     * @param emf entity manager factory for managing persistence contexts
     */
    public ParkingareaJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    /**
     * Creates and returns a new {@link EntityManager} instance.
     *
     * @return newly created EntityManager
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Entity Persistence Operations ──────────────────────────────────────── */

    /**
     * Persists a new {@link Parkingarea} entity in the database.
     * Attaches associated {@link Parkingslot} entities within an active transaction block.
     *
     * @param parkingarea parking area entity instance to persist
     * @throws PreexistingEntityException if a parking area with the same ID already exists
     * @throws Exception if transaction failure occurs during persistence
     */
    public void create(Parkingarea parkingarea) throws PreexistingEntityException, Exception {
        if (parkingarea.getParkingslotList() == null) {
            parkingarea.setParkingslotList(new ArrayList<Parkingslot>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            List<Parkingslot> attachedParkingslotList = new ArrayList<Parkingslot>();
            for (Parkingslot parkingslotListParkingslotToAttach : parkingarea.getParkingslotList()) {
                parkingslotListParkingslotToAttach = em.getReference(parkingslotListParkingslotToAttach.getClass(), parkingslotListParkingslotToAttach.getSlotId());
                attachedParkingslotList.add(parkingslotListParkingslotToAttach);
            }
            parkingarea.setParkingslotList(attachedParkingslotList);
            if (parkingarea.getFloorId() != null && parkingarea.getFloorId().getFloorId() != null) {
                dto.Floor floorId = em.getReference(dto.Floor.class, parkingarea.getFloorId().getFloorId());
                parkingarea.setFloorId(floorId);
            }
            em.persist(parkingarea);
            for (Parkingslot parkingslotListParkingslot : parkingarea.getParkingslotList()) {
                Parkingarea oldAreaIdOfParkingslotListParkingslot = parkingslotListParkingslot.getAreaId();
                parkingslotListParkingslot.setAreaId(parkingarea);
                parkingslotListParkingslot = em.merge(parkingslotListParkingslot);
                if (oldAreaIdOfParkingslotListParkingslot != null) {
                    oldAreaIdOfParkingslotListParkingslot.getParkingslotList().remove(parkingslotListParkingslot);
                    oldAreaIdOfParkingslotListParkingslot = em.merge(oldAreaIdOfParkingslotListParkingslot);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (parkingarea.getAreaId() != null && findParkingarea(parkingarea.getAreaId()) != null) {
                throw new PreexistingEntityException("Parkingarea " + parkingarea + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing {@link Parkingarea} entity in the database.
     * Validates that non-nullable parking slot area references are maintained before committing transaction.
     *
     * @param parkingarea entity instance with updated fields
     * @throws IllegalOrphanException if an associated parking slot would be left without a parking area reference
     * @throws NonexistentEntityException if the parking area entity no longer exists
     * @throws Exception if transaction failure occurs during update
     */
    public void edit(Parkingarea parkingarea) throws IllegalOrphanException, NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Parkingarea persistentParkingarea = em.find(Parkingarea.class, parkingarea.getAreaId());
            List<Parkingslot> parkingslotListOld = persistentParkingarea.getParkingslotList();
            List<Parkingslot> parkingslotListNew = parkingarea.getParkingslotList();
            List<String> illegalOrphanMessages = null;
            for (Parkingslot parkingslotListOldParkingslot : parkingslotListOld) {
                if (!parkingslotListNew.contains(parkingslotListOldParkingslot)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Parkingslot " + parkingslotListOldParkingslot + " since its areaId field is not nullable.");
                }
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            List<Parkingslot> attachedParkingslotListNew = new ArrayList<Parkingslot>();
            for (Parkingslot parkingslotListNewParkingslotToAttach : parkingslotListNew) {
                parkingslotListNewParkingslotToAttach = em.getReference(parkingslotListNewParkingslotToAttach.getClass(), parkingslotListNewParkingslotToAttach.getSlotId());
                attachedParkingslotListNew.add(parkingslotListNewParkingslotToAttach);
            }
            parkingslotListNew = attachedParkingslotListNew;
            parkingarea.setParkingslotList(parkingslotListNew);
            if (parkingarea.getFloorId() != null && parkingarea.getFloorId().getFloorId() != null) {
                dto.Floor floorId = em.getReference(dto.Floor.class, parkingarea.getFloorId().getFloorId());
                parkingarea.setFloorId(floorId);
            }
            parkingarea = em.merge(parkingarea);
            for (Parkingslot parkingslotListNewParkingslot : parkingslotListNew) {
                if (!parkingslotListOld.contains(parkingslotListNewParkingslot)) {
                    Parkingarea oldAreaIdOfParkingslotListNewParkingslot = parkingslotListNewParkingslot.getAreaId();
                    parkingslotListNewParkingslot.setAreaId(parkingarea);
                    parkingslotListNewParkingslot = em.merge(parkingslotListNewParkingslot);
                    if (oldAreaIdOfParkingslotListNewParkingslot != null && !oldAreaIdOfParkingslotListNewParkingslot.equals(parkingarea)) {
                        oldAreaIdOfParkingslotListNewParkingslot.getParkingslotList().remove(parkingslotListNewParkingslot);
                        oldAreaIdOfParkingslotListNewParkingslot = em.merge(oldAreaIdOfParkingslotListNewParkingslot);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = parkingarea.getAreaId();
                if (findParkingarea(id) == null) {
                    throw new NonexistentEntityException("The parkingarea with id " + id + " no longer exists.");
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
     * Deletes a {@link Parkingarea} entity by primary key ID.
     * Verifies that no dependent {@link Parkingslot} entities exist prior to deletion.
     *
     * @param id primary key identifier of entity to delete
     * @throws IllegalOrphanException if dependent parking slot records remain linked
     * @throws NonexistentEntityException if entity is not found
     */
    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Parkingarea parkingarea;
            try {
                parkingarea = em.getReference(Parkingarea.class, id);
                parkingarea.getAreaId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The parkingarea with id " + id + " no longer exists.", enfe);
            }
            List<String> illegalOrphanMessages = null;
            List<Parkingslot> parkingslotListOrphanCheck = parkingarea.getParkingslotList();
            for (Parkingslot parkingslotListOrphanCheckParkingslot : parkingslotListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Parkingarea (" + parkingarea + ") cannot be destroyed since the Parkingslot " + parkingslotListOrphanCheckParkingslot + " in its parkingslotList field has a non-nullable areaId field.");
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            em.remove(parkingarea);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Query & Retrieval Operations ────────────────────────────────────────── */

    /**
     * Retrieves all {@link Parkingarea} entities.
     *
     * @return list of all parking area entities
     */
    public List<Parkingarea> findParkingareaEntities() {
        return findParkingareaEntities(true, -1, -1);
    }

    /**
     * Retrieves a paginated list of {@link Parkingarea} entities.
     *
     * @param maxResults  maximum number of records to return
     * @param firstResult index of first result record
     * @return paginated list of parking area entities
     */
    public List<Parkingarea> findParkingareaEntities(int maxResults, int firstResult) {
        return findParkingareaEntities(false, maxResults, firstResult);
    }

    private List<Parkingarea> findParkingareaEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Parkingarea.class));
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

    /**
     * Finds a single {@link Parkingarea} entity by primary key ID.
     *
     * @param id primary key identifier
     * @return matching entity or null if not found
     */
    public Parkingarea findParkingarea(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Parkingarea.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Returns the total count of {@link Parkingarea} entities in the database.
     *
     * @return total record count
     */
    public int getParkingareaCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Parkingarea> rt = cq.from(Parkingarea.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
}

