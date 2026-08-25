package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Customer;
import dto.Ticket;
import dto.Vehicle;
import dto.VehicleOwnershipHistory;
import dto.Vehicletype;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Query;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;

/**
 * JPA controller for managing {@link Vehicle} entity persistence.
 * Handles database CRUD operations and manages entity relationships with {@link Customer}, {@link Vehicletype}, and {@link Ticket}.
 */
public class VehicleJpaController implements Serializable {

    /* ── Persistence & Initialization ───────────────────────────────────────── */

    private EntityManagerFactory emf = null;

    /**
     * Constructs controller with the specified {@link EntityManagerFactory}.
     *
     * @param emf entity manager factory for managing persistence contexts
     */
    public VehicleJpaController(EntityManagerFactory emf) {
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
     * Persists a new {@link Vehicle} entity in the database.
     * Attaches linked {@link Customer}, {@link Vehicletype}, and {@link Ticket} entities within a transaction.
     *
     * @param vehicle vehicle entity instance to persist
     * @throws PreexistingEntityException if a vehicle with the same ID already exists
     * @throws Exception if transaction failure occurs during persistence
     */
    public void create(Vehicle vehicle) throws PreexistingEntityException, Exception {
        if (vehicle.getTicketList() == null) {
            vehicle.setTicketList(new ArrayList<Ticket>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Customer customerId = vehicle.getCustomerId();
            if (customerId != null) {
                customerId = em.getReference(customerId.getClass(), customerId.getCustomerId());
                vehicle.setCustomerId(customerId);
            }
            Vehicletype vehicleTypeId = vehicle.getVehicleTypeId();
            if (vehicleTypeId != null) {
                vehicleTypeId = em.getReference(vehicleTypeId.getClass(), vehicleTypeId.getVehicleTypeId());
                vehicle.setVehicleTypeId(vehicleTypeId);
            }
            List<Ticket> attachedTicketList = new ArrayList<Ticket>();
            for (Ticket ticketListTicketToAttach : vehicle.getTicketList()) {
                ticketListTicketToAttach = em.getReference(ticketListTicketToAttach.getClass(), ticketListTicketToAttach.getTicketId());
                attachedTicketList.add(ticketListTicketToAttach);
            }
            vehicle.setTicketList(attachedTicketList);
            em.persist(vehicle);
            if (customerId != null) {
                customerId.getVehicleList().add(vehicle);
                customerId = em.merge(customerId);
            }
            if (vehicleTypeId != null) {
                vehicleTypeId.getVehicleList().add(vehicle);
                vehicleTypeId = em.merge(vehicleTypeId);
            }
            for (Ticket ticketListTicket : vehicle.getTicketList()) {
                Vehicle oldVehicleIdOfTicketListTicket = ticketListTicket.getVehicleId();
                ticketListTicket.setVehicleId(vehicle);
                ticketListTicket = em.merge(ticketListTicket);
                if (oldVehicleIdOfTicketListTicket != null) {
                    oldVehicleIdOfTicketListTicket.getTicketList().remove(ticketListTicket);
                    oldVehicleIdOfTicketListTicket = em.merge(oldVehicleIdOfTicketListTicket);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findVehicle(vehicle.getVehicleId()) != null) {
                throw new PreexistingEntityException("Vehicle " + vehicle + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing {@link Vehicle} entity in the database.
     * Synchronizes relational state changes across associated {@link Customer}, {@link Vehicletype}, and {@link Ticket} entities.
     *
     * @param vehicle vehicle entity instance with updated fields
     * @throws NonexistentEntityException if the vehicle entity no longer exists
     * @throws Exception if transaction failure occurs during update
     */
    public void edit(Vehicle vehicle) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Vehicle persistentVehicle = em.find(Vehicle.class, vehicle.getVehicleId());
            Customer customerIdOld = persistentVehicle.getCustomerId();
            Customer customerIdNew = vehicle.getCustomerId();
            Vehicletype vehicleTypeIdOld = persistentVehicle.getVehicleTypeId();
            Vehicletype vehicleTypeIdNew = vehicle.getVehicleTypeId();
            List<Ticket> ticketListOld = persistentVehicle.getTicketList();
            List<Ticket> ticketListNew = vehicle.getTicketList();
            if (customerIdNew != null) {
                customerIdNew = em.getReference(customerIdNew.getClass(), customerIdNew.getCustomerId());
                vehicle.setCustomerId(customerIdNew);
            }
            if (vehicleTypeIdNew != null) {
                vehicleTypeIdNew = em.getReference(vehicleTypeIdNew.getClass(), vehicleTypeIdNew.getVehicleTypeId());
                vehicle.setVehicleTypeId(vehicleTypeIdNew);
            }
            List<Ticket> attachedTicketListNew = new ArrayList<Ticket>();
            for (Ticket ticketListNewTicketToAttach : ticketListNew) {
                ticketListNewTicketToAttach = em.getReference(ticketListNewTicketToAttach.getClass(), ticketListNewTicketToAttach.getTicketId());
                attachedTicketListNew.add(ticketListNewTicketToAttach);
            }
            ticketListNew = attachedTicketListNew;
            vehicle.setTicketList(ticketListNew);
            vehicle = em.merge(vehicle);
            if (customerIdOld != null && !customerIdOld.equals(customerIdNew)) {
                customerIdOld.getVehicleList().remove(vehicle);
                customerIdOld = em.merge(customerIdOld);
            }
            if (customerIdNew != null && !customerIdNew.equals(customerIdOld)) {
                customerIdNew.getVehicleList().add(vehicle);
                customerIdNew = em.merge(customerIdNew);
            }
            if (vehicleTypeIdOld != null && !vehicleTypeIdOld.equals(vehicleTypeIdNew)) {
                vehicleTypeIdOld.getVehicleList().remove(vehicle);
                vehicleTypeIdOld = em.merge(vehicleTypeIdOld);
            }
            if (vehicleTypeIdNew != null && !vehicleTypeIdNew.equals(vehicleTypeIdOld)) {
                vehicleTypeIdNew.getVehicleList().add(vehicle);
                vehicleTypeIdNew = em.merge(vehicleTypeIdNew);
            }
            for (Ticket ticketListOldTicket : ticketListOld) {
                if (!ticketListNew.contains(ticketListOldTicket)) {
                    ticketListOldTicket.setVehicleId(null);
                    ticketListOldTicket = em.merge(ticketListOldTicket);
                }
            }
            for (Ticket ticketListNewTicket : ticketListNew) {
                if (!ticketListOld.contains(ticketListNewTicket)) {
                    Vehicle oldVehicleIdOfTicketListNewTicket = ticketListNewTicket.getVehicleId();
                    ticketListNewTicket.setVehicleId(vehicle);
                    ticketListNewTicket = em.merge(ticketListNewTicket);
                    if (oldVehicleIdOfTicketListNewTicket != null && !oldVehicleIdOfTicketListNewTicket.equals(vehicle)) {
                        oldVehicleIdOfTicketListNewTicket.getTicketList().remove(ticketListNewTicket);
                        oldVehicleIdOfTicketListNewTicket = em.merge(oldVehicleIdOfTicketListNewTicket);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = vehicle.getVehicleId();
                if (findVehicle(id) == null) {
                    throw new NonexistentEntityException("The vehicle with id " + id + " no longer exists.");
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
     * Deletes a {@link Vehicle} entity by primary key ID.
     * Unlinks references in related {@link Customer}, {@link Vehicletype}, and {@link Ticket} entities.
     *
     * @param id primary key identifier of vehicle entity to delete
     * @throws NonexistentEntityException if entity is not found
     */
    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Vehicle vehicle;
            try {
                vehicle = em.getReference(Vehicle.class, id);
                vehicle.getVehicleId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The vehicle with id " + id + " no longer exists.", enfe);
            }
            Customer customerId = vehicle.getCustomerId();
            if (customerId != null) {
                customerId.getVehicleList().remove(vehicle);
                customerId = em.merge(customerId);
            }
            Vehicletype vehicleTypeId = vehicle.getVehicleTypeId();
            if (vehicleTypeId != null) {
                vehicleTypeId.getVehicleList().remove(vehicle);
                vehicleTypeId = em.merge(vehicleTypeId);
            }
            List<Ticket> ticketList = vehicle.getTicketList();
            for (Ticket ticketListTicket : ticketList) {
                ticketListTicket.setVehicleId(null);
                ticketListTicket = em.merge(ticketListTicket);
            }
            em.remove(vehicle);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Query & Retrieval Operations ────────────────────────────────────────── */

    /**
     * Retrieves all {@link Vehicle} entities.
     *
     * @return list of all vehicle entities
     */
    public List<Vehicle> findVehicleEntities() {
        return findVehicleEntities(true, -1, -1);
    }

    /**
     * Retrieves a paginated list of {@link Vehicle} entities.
     *
     * @param maxResults  maximum number of records to return
     * @param firstResult index of first result record
     * @return paginated list of vehicle entities
     */
    public List<Vehicle> findVehicleEntities(int maxResults, int firstResult) {
        return findVehicleEntities(false, maxResults, firstResult);
    }

    private List<Vehicle> findVehicleEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Vehicle.class));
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
     * Finds a single {@link Vehicle} entity by primary key ID.
     *
     * @param id primary key identifier
     * @return matching vehicle entity or null if not found
     */
    public Vehicle findVehicle(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Vehicle.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Retrieves vehicles registered to a customer account.
     *
     * @param customerId authenticated customer identifier
     * @return vehicles belonging to the customer
     */
    public List<Vehicle> findByCustomerId(Integer customerId) {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT v FROM Vehicle v WHERE v.customerId.customerId = :customerId",
                    Vehicle.class)
                    .setParameter("customerId", customerId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Loads vehicles whose license plates match any of the given values, in one query.
     */
    public List<Vehicle> findByLicensePlates(List<String> licensePlates) {
        if (licensePlates == null || licensePlates.isEmpty()) {
            return Collections.emptyList();
        }
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT v FROM Vehicle v WHERE v.licensePlate IN :plates",
                    Vehicle.class)
                    .setParameter("plates", licensePlates)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Finds a vehicle registered to a customer account for the given license
     * plate, ignoring separators, spaces and letter casing.
     *
     * @param licensePlate raw license plate value
     * @return the first owned vehicle matching the plate, or {@code null} when none
     */
    public Vehicle findRegisteredByPlate(String licensePlate) {
        String normalized = utils.InputValidator.normalizePlate(licensePlate);
        if (normalized.isEmpty()) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            List<Vehicle> list = em.createNativeQuery(
                    "SELECT * FROM Vehicle WHERE UPPER(REPLACE(REPLACE(REPLACE(license_plate, '-', ''), ' ', ''), '.', '')) = ?1",
                    Vehicle.class)
                    .setParameter(1, normalized)
                    .getResultList();
            for (Vehicle vehicle : list) {
                if (vehicle.getCustomerId() != null) {
                    return vehicle;
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /**
     * Returns the total count of {@link Vehicle} entities in the database.
     *
     * @return total vehicle record count
     */
    public int getVehicleCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Vehicle> rt = cq.from(Vehicle.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Filter payload for the admin vehicle directory. Null/empty fields are ignored.
     */
    public static class DirectoryFilter {
        public String queryText;
        public String vehicleTypeName;
        public String ownership;
        public Date startDate;
        public Date endExclusive;
    }

    /**
     * Unfiltered directory metrics for the admin stats cards.
     */
    public static class DirectoryStats {
        public int total;
        public int cars;
        public int motorbikes;
        public int disputed;
    }

    /**
     * Counts vehicles matching the directory filter (same predicates as {@link #findDirectoryPage}).
     */
    public int countDirectory(DirectoryFilter filter) {
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<Vehicle> vehicle = cq.from(Vehicle.class);
            cq.select(cb.count(vehicle));
            List<Predicate> predicates = directoryPredicates(cb, cq, vehicle, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Returns one page of vehicles matching the directory filter, newest first.
     */
    public List<Vehicle> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Vehicle> cq = cb.createQuery(Vehicle.class);
            Root<Vehicle> vehicle = cq.from(Vehicle.class);
            cq.select(vehicle);
            List<Predicate> predicates = directoryPredicates(cb, cq, vehicle, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(vehicle.get("createdAt")), cb.desc(vehicle.get("vehicleId")));
            Query query = em.createQuery(cq);
            query.setFirstResult(Math.max(0, firstResult));
            query.setMaxResults(Math.max(1, maxResults));
            @SuppressWarnings("unchecked")
            List<Vehicle> results = query.getResultList();
            return results;
        } finally {
            em.close();
        }
    }

    /**
     * Unfiltered counts used by the Registered Vehicles stats cards.
     */
    public DirectoryStats loadDirectoryStats() {
        DirectoryStats stats = new DirectoryStats();
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();

            CriteriaQuery<Long> totalQuery = cb.createQuery(Long.class);
            totalQuery.select(cb.count(totalQuery.from(Vehicle.class)));
            Long total = em.createQuery(totalQuery).getSingleResult();
            stats.total = total == null ? 0 : total.intValue();

            stats.cars = countByTypeNameContains(em, cb, new String[] { "car", "sedan", "suv" });
            stats.motorbikes = countByTypeNameContains(em, cb, new String[] { "moto", "bike" });

            CriteriaQuery<Long> disputedQuery = cb.createQuery(Long.class);
            Root<Vehicle> disputedRoot = disputedQuery.from(Vehicle.class);
            disputedQuery.select(cb.count(disputedRoot));
            Subquery<Long> historyExists = disputedQuery.subquery(Long.class);
            Root<VehicleOwnershipHistory> history = historyExists.from(VehicleOwnershipHistory.class);
            historyExists.select(cb.literal(1L));
            historyExists.where(cb.equal(history.get("vehicle"), disputedRoot));
            disputedQuery.where(cb.exists(historyExists));
            Long disputed = em.createQuery(disputedQuery).getSingleResult();
            stats.disputed = disputed == null ? 0 : disputed.intValue();
            return stats;
        } finally {
            em.close();
        }
    }

    private int countByTypeNameContains(EntityManager em, CriteriaBuilder cb, String[] tokens) {
        CriteriaQuery<Long> cq = cb.createQuery(Long.class);
        Root<Vehicle> vehicle = cq.from(Vehicle.class);
        cq.select(cb.count(vehicle));
        Expression<String> typeName = cb.lower(cb.coalesce(vehicle.get("vehicleTypeId").<String>get("typeName"), cb.literal("")));
        List<Predicate> likes = new ArrayList<Predicate>();
        for (int i = 0; i < tokens.length; i++) {
            likes.add(cb.like(typeName, "%" + tokens[i] + "%"));
        }
        cq.where(cb.or(likes.toArray(new Predicate[0])));
        Long count = em.createQuery(cq).getSingleResult();
        return count == null ? 0 : count.intValue();
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, CriteriaQuery<?> query,
            Root<Vehicle> vehicle, DirectoryFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }

        if (filter.queryText != null && !filter.queryText.trim().isEmpty()) {
            String pattern = "%" + escapeLike(filter.queryText.trim().toLowerCase(Locale.ROOT)) + "%";
            Join<Vehicle, Customer> owner = vehicle.join("customerId", JoinType.LEFT);
            Expression<String> plate = cb.lower(cb.coalesce(vehicle.<String>get("licensePlate"), cb.literal("")));
            Expression<String> model = cb.lower(cb.coalesce(vehicle.<String>get("model"), cb.literal("")));
            Expression<String> color = cb.lower(cb.coalesce(vehicle.<String>get("color"), cb.literal("")));
            Expression<String> ownerName = cb.lower(cb.coalesce(owner.<String>get("name"), cb.literal("")));
            Expression<String> ownerEmail = cb.lower(cb.coalesce(owner.<String>get("email"), cb.literal("")));
            predicates.add(cb.or(
                    cb.like(plate, pattern, '\\'),
                    cb.like(model, pattern, '\\'),
                    cb.like(color, pattern, '\\'),
                    cb.like(ownerName, pattern, '\\'),
                    cb.like(ownerEmail, pattern, '\\')
            ));
        }

        if (filter.vehicleTypeName != null && !filter.vehicleTypeName.trim().isEmpty()) {
            predicates.add(cb.equal(vehicle.get("vehicleTypeId").get("typeName"), filter.vehicleTypeName.trim()));
        }

        if (filter.ownership != null) {
            String ownership = filter.ownership.trim().toLowerCase(Locale.ROOT);
            if ("owned".equals(ownership)) {
                predicates.add(cb.isNotNull(vehicle.get("customerId")));
            } else if ("unowned".equals(ownership)) {
                predicates.add(cb.isNull(vehicle.get("customerId")));
            } else if ("history".equals(ownership)) {
                Subquery<Long> historyExists = query.subquery(Long.class);
                Root<VehicleOwnershipHistory> history = historyExists.from(VehicleOwnershipHistory.class);
                historyExists.select(cb.literal(1L));
                historyExists.where(cb.equal(history.get("vehicle"), vehicle));
                predicates.add(cb.exists(historyExists));
            }
        }

        if (filter.startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(vehicle.<Date>get("createdAt"), filter.startDate));
        }
        if (filter.endExclusive != null) {
            predicates.add(cb.lessThan(vehicle.<Date>get("createdAt"), filter.endExclusive));
        }
        return predicates;
    }

    private static String escapeLike(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}

