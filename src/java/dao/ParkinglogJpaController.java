package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Parkinglog;
import dto.Staff;
import dto.Ticket;

import java.io.Serializable;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Query;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;

/**
 * JPA controller for managing {@link Parkinglog} entity persistence.
 * Handles database CRUD operations and manages entity relationships with {@link Staff} and {@link Ticket}.
 */
public class ParkinglogJpaController implements Serializable {

    /* ── Persistence & Initialization ───────────────────────────────────────── */

    private EntityManagerFactory emf = null;

    /**
     * Constructs controller with the given {@link EntityManagerFactory}.
     *
     * @param emf entity manager factory for managing persistence contexts
     */
    public ParkinglogJpaController(EntityManagerFactory emf) {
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
     * Persists a new {@link Parkinglog} entity in the database.
     * Attaches linked {@link Staff} and {@link Ticket} entities within a transaction block.
     *
     * @param parkinglog entity instance to persist
     * @throws PreexistingEntityException if an entity with the same ID already exists
     * @throws Exception if transaction failure occurs during execution
     */
    public void create(Parkinglog parkinglog) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Staff staffId = parkinglog.getStaffId();
            if (staffId != null) {
                staffId = em.getReference(staffId.getClass(), staffId.getStaffId());
                parkinglog.setStaffId(staffId);
            }
            Ticket ticketId = parkinglog.getTicketId();
            if (ticketId != null) {
                ticketId = em.getReference(ticketId.getClass(), ticketId.getTicketId());
                parkinglog.setTicketId(ticketId);
            }
            em.persist(parkinglog);
            if (staffId != null) {
                staffId.getParkinglogList().add(parkinglog);
                staffId = em.merge(staffId);
            }
            if (ticketId != null) {
                ticketId.getParkinglogList().add(parkinglog);
                ticketId = em.merge(ticketId);
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findParkinglog(parkinglog.getLogId()) != null) {
                throw new PreexistingEntityException("Parkinglog " + parkinglog + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing {@link Parkinglog} entity in the database.
     * Synchronizes relational state changes for modified {@link Staff} or {@link Ticket} associations.
     *
     * @param parkinglog entity instance with updated fields
     * @throws NonexistentEntityException if the entity no longer exists
     * @throws Exception if transaction failure occurs during execution
     */
    public void edit(Parkinglog parkinglog) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Parkinglog persistentParkinglog = em.find(Parkinglog.class, parkinglog.getLogId());
            Staff staffIdOld = persistentParkinglog.getStaffId();
            Staff staffIdNew = parkinglog.getStaffId();
            Ticket ticketIdOld = persistentParkinglog.getTicketId();
            Ticket ticketIdNew = parkinglog.getTicketId();
            if (staffIdNew != null) {
                staffIdNew = em.getReference(staffIdNew.getClass(), staffIdNew.getStaffId());
                parkinglog.setStaffId(staffIdNew);
            }
            if (ticketIdNew != null) {
                ticketIdNew = em.getReference(ticketIdNew.getClass(), ticketIdNew.getTicketId());
                parkinglog.setTicketId(ticketIdNew);
            }
            parkinglog = em.merge(parkinglog);
            if (staffIdOld != null && !staffIdOld.equals(staffIdNew)) {
                staffIdOld.getParkinglogList().remove(parkinglog);
                staffIdOld = em.merge(staffIdOld);
            }
            if (staffIdNew != null && !staffIdNew.equals(staffIdOld)) {
                staffIdNew.getParkinglogList().add(parkinglog);
                staffIdNew = em.merge(staffIdNew);
            }
            if (ticketIdOld != null && !ticketIdOld.equals(ticketIdNew)) {
                ticketIdOld.getParkinglogList().remove(parkinglog);
                ticketIdOld = em.merge(ticketIdOld);
            }
            if (ticketIdNew != null && !ticketIdNew.equals(ticketIdOld)) {
                ticketIdNew.getParkinglogList().add(parkinglog);
                ticketIdNew = em.merge(ticketIdNew);
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = parkinglog.getLogId();
                if (findParkinglog(id) == null) {
                    throw new NonexistentEntityException("The parkinglog with id " + id + " no longer exists.");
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
     * Removes a {@link Parkinglog} entity by primary key ID.
     * Clears references in related {@link Staff} and {@link Ticket} entities.
     *
     * @param id primary key identifier of entity to delete
     * @throws NonexistentEntityException if entity is not found
     */
    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Parkinglog parkinglog;
            try {
                parkinglog = em.getReference(Parkinglog.class, id);
                parkinglog.getLogId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The parkinglog with id " + id + " no longer exists.", enfe);
            }
            Staff staffId = parkinglog.getStaffId();
            if (staffId != null) {
                staffId.getParkinglogList().remove(parkinglog);
                staffId = em.merge(staffId);
            }
            Ticket ticketId = parkinglog.getTicketId();
            if (ticketId != null) {
                ticketId.getParkinglogList().remove(parkinglog);
                ticketId = em.merge(ticketId);
            }
            em.remove(parkinglog);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Query & Retrieval Operations ────────────────────────────────────────── */

    /**
     * Retrieves all {@link Parkinglog} entities.
     *
     * @return list of all parking log entities
     */
    public List<Parkinglog> findParkinglogEntities() {
        return findParkinglogEntities(true, -1, -1);
    }

    /**
     * Retrieves a paginated list of {@link Parkinglog} entities.
     *
     * @param maxResults  maximum number of records to return
     * @param firstResult index of first result record
     * @return paginated list of parking log entities
     */
    public List<Parkinglog> findParkinglogEntities(int maxResults, int firstResult) {
        return findParkinglogEntities(false, maxResults, firstResult);
    }

    private List<Parkinglog> findParkinglogEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Parkinglog.class));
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
     * Finds a single {@link Parkinglog} entity by primary key ID.
     *
     * @param id primary key identifier
     * @return matching entity or null if not found
     */
    public Parkinglog findParkinglog(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Parkinglog.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Returns the total count of {@link Parkinglog} entities in the database.
     *
     * @return total record count
     */
    public int getParkinglogCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Parkinglog> rt = cq.from(Parkinglog.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
}

