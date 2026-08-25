package dao;

import dao.exceptions.IllegalOrphanException;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import dto.Vehicle;
import utils.JpaFactory;
import utils.PasswordUtils;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityNotFoundException;
import javax.persistence.Query;
import javax.persistence.criteria.AbstractQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;

/**
 * JPA controller for managing {@link Customer} entity persistence.
 * Handles database CRUD operations and manages entity relationships with associated {@link Vehicle} entities,
 * enforcing foreign key integrity constraints.
 */
public class CustomerJpaController implements Serializable {

    /* ── Persistence & Initialization ───────────────────────────────────────── */

    private EntityManagerFactory emf = null;

    /**
     * Constructs controller with the specified {@link EntityManagerFactory}.
     *
     * @param emf entity manager factory for managing persistence contexts
     */
    public CustomerJpaController(EntityManagerFactory emf) {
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
     * Persists a new {@link Customer} entity in the database.
     * Connects related {@link Vehicle} entities within a transaction block.
     *
     * @param customer customer entity instance to persist
     * @throws PreexistingEntityException if a customer with the same ID already exists
     * @throws Exception if transaction failure occurs during execution
     */
    public void create(Customer customer) throws PreexistingEntityException, Exception {
        if (customer.getVehicleList() == null) {
            customer.setVehicleList(new ArrayList<Vehicle>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            List<Vehicle> attachedVehicleList = new ArrayList<Vehicle>();
            for (Vehicle vehicleListVehicleToAttach : customer.getVehicleList()) {
                vehicleListVehicleToAttach = em.getReference(vehicleListVehicleToAttach.getClass(), vehicleListVehicleToAttach.getVehicleId());
                attachedVehicleList.add(vehicleListVehicleToAttach);
            }
            customer.setVehicleList(attachedVehicleList);
            em.persist(customer);
            for (Vehicle vehicleListVehicle : customer.getVehicleList()) {
                Customer oldCustomerIdOfVehicleListVehicle = vehicleListVehicle.getCustomerId();
                vehicleListVehicle.setCustomerId(customer);
                vehicleListVehicle = em.merge(vehicleListVehicle);
                if (oldCustomerIdOfVehicleListVehicle != null) {
                    oldCustomerIdOfVehicleListVehicle.getVehicleList().remove(vehicleListVehicle);
                    oldCustomerIdOfVehicleListVehicle = em.merge(oldCustomerIdOfVehicleListVehicle);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findCustomer(customer.getCustomerId()) != null) {
                throw new PreexistingEntityException("Customer " + customer + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Updates an existing {@link Customer} entity in the database.
     * Validates that non-nullable vehicle associations are retained before committing changes.
     *
     * @param customer entity instance with updated fields
     * @throws IllegalOrphanException if an associated vehicle would be left without a customer reference
     * @throws NonexistentEntityException if the customer entity no longer exists
     * @throws Exception if transaction failure occurs during execution
     */
    public void edit(Customer customer) throws IllegalOrphanException, NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Customer persistentCustomer = em.find(Customer.class, customer.getCustomerId());
            List<Vehicle> vehicleListOld = persistentCustomer.getVehicleList();
            List<Vehicle> vehicleListNew = customer.getVehicleList();
            List<String> illegalOrphanMessages = null;
            for (Vehicle vehicleListOldVehicle : vehicleListOld) {
                if (!vehicleListNew.contains(vehicleListOldVehicle)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Vehicle " + vehicleListOldVehicle + " since its customerId field is not nullable.");
                }
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            List<Vehicle> attachedVehicleListNew = new ArrayList<Vehicle>();
            for (Vehicle vehicleListNewVehicleToAttach : vehicleListNew) {
                vehicleListNewVehicleToAttach = em.getReference(vehicleListNewVehicleToAttach.getClass(), vehicleListNewVehicleToAttach.getVehicleId());
                attachedVehicleListNew.add(vehicleListNewVehicleToAttach);
            }
            vehicleListNew = attachedVehicleListNew;
            customer.setVehicleList(vehicleListNew);
            customer = em.merge(customer);
            for (Vehicle vehicleListNewVehicle : vehicleListNew) {
                if (!vehicleListOld.contains(vehicleListNewVehicle)) {
                    Customer oldCustomerIdOfVehicleListNewVehicle = vehicleListNewVehicle.getCustomerId();
                    vehicleListNewVehicle.setCustomerId(customer);
                    vehicleListNewVehicle = em.merge(vehicleListNewVehicle);
                    if (oldCustomerIdOfVehicleListNewVehicle != null && !oldCustomerIdOfVehicleListNewVehicle.equals(customer)) {
                        oldCustomerIdOfVehicleListNewVehicle.getVehicleList().remove(vehicleListNewVehicle);
                        oldCustomerIdOfVehicleListNewVehicle = em.merge(oldCustomerIdOfVehicleListNewVehicle);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = customer.getCustomerId();
                if (findCustomer(id) == null) {
                    throw new NonexistentEntityException("The customer with id " + id + " no longer exists.");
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
     * Deletes a {@link Customer} entity by primary key ID.
     * Verifies that no dependent {@link Vehicle} entities exist before deletion.
     *
     * @param id primary key identifier of customer to delete
     * @throws IllegalOrphanException if dependent vehicle records remain associated
     * @throws NonexistentEntityException if customer entity is not found
     */
    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Customer customer;
            try {
                customer = em.getReference(Customer.class, id);
                customer.getCustomerId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The customer with id " + id + " no longer exists.", enfe);
            }
            List<String> illegalOrphanMessages = null;
            List<Vehicle> vehicleListOrphanCheck = customer.getVehicleList();
            for (Vehicle vehicleListOrphanCheckVehicle : vehicleListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Customer (" + customer + ") cannot be destroyed since the Vehicle " + vehicleListOrphanCheckVehicle + " in its vehicleList field has a non-nullable customerId field.");
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            em.remove(customer);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Query & Retrieval Operations ────────────────────────────────────────── */

    /**
     * Retrieves all {@link Customer} entities.
     *
     * @return list of all customer entities
     */
    public List<Customer> findCustomerEntities() {
        return findCustomerEntities(true, -1, -1);
    }

    /**
     * Retrieves a paginated list of {@link Customer} entities.
     *
     * @param maxResults  maximum number of records to return
     * @param firstResult index of first result record
     * @return paginated list of customer entities
     */
    public List<Customer> findCustomerEntities(int maxResults, int firstResult) {
        return findCustomerEntities(false, maxResults, firstResult);
    }

    private List<Customer> findCustomerEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Customer> rt = cq.from(Customer.class);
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

    /**
     * Finds a single {@link Customer} entity by primary key ID.
     *
     * @param id primary key identifier
     * @return matching customer entity or null if not found
     */
    public Customer findCustomer(Integer id) {
        if (id == null) return null;
        EntityManager em = getEntityManager();
        try {
            return em.find(Customer.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Returns the total count of {@link Customer} entities in the database.
     *
     * @return total customer record count
     */
    public int getCustomerCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Customer> rt = cq.from(Customer.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Filter payload for the admin customer directory. Null/empty fields are ignored.
     * {@code queryText} is matched against name and email (case-insensitive LIKE).
     * {@code status} is the persisted status code (e.g. ACTIVE). Dates use {@code createdAt}.
     */
    public static class DirectoryFilter {
        public String queryText;
        public String status;
        public Date startDate;
        public Date endExclusive;
        public Integer minBookings;
        public Integer minPasses;
    }

    /**
     * Booking and monthly-pass counts keyed by customer id. Missing keys mean zero.
     */
    public static class ActivityCounts {
        private final Map<Integer, Integer> bookingCounts = new HashMap<Integer, Integer>();
        private final Map<Integer, Integer> passCounts = new HashMap<Integer, Integer>();

        public int bookingsFor(Integer customerId) {
            Integer value = bookingCounts.get(customerId);
            return value == null ? 0 : value.intValue();
        }

        public int passesFor(Integer customerId) {
            Integer value = passCounts.get(customerId);
            return value == null ? 0 : value.intValue();
        }
    }

    /**
     * Counts customers matching the directory filter (same predicates as {@link #findDirectoryPage}).
     */
    public int countDirectory(DirectoryFilter filter) {
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<Customer> customer = cq.from(Customer.class);
            cq.select(cb.count(customer));
            List<Predicate> predicates = directoryPredicates(cb, cq, customer, filter);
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
     * Returns one page of customers matching the directory filter, newest first.
     * Does not initialize booking or monthly-pass collections.
     */
    public List<Customer> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Customer> cq = cb.createQuery(Customer.class);
            Root<Customer> customer = cq.from(Customer.class);
            cq.select(customer);
            List<Predicate> predicates = directoryPredicates(cb, cq, customer, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(customer.get("createdAt")), cb.desc(customer.get("customerId")));
            Query query = em.createQuery(cq);
            query.setFirstResult(Math.max(0, firstResult));
            query.setMaxResults(Math.max(1, maxResults));
            @SuppressWarnings("unchecked")
            List<Customer> results = query.getResultList();
            return results;
        } finally {
            em.close();
        }
    }

    /**
     * Batch-counts bookings and monthly passes for the given customer ids (two GROUP BY queries).
     */
    public ActivityCounts countActivityByCustomerIds(List<Integer> ids) {
        ActivityCounts counts = new ActivityCounts();
        if (ids == null || ids.isEmpty()) {
            return counts;
        }
        EntityManager em = getEntityManager();
        try {
            List<Object[]> bookingRows = em.createQuery(
                    "SELECT b.customer.customerId, COUNT(b) FROM Booking b WHERE b.customer.customerId IN :ids GROUP BY b.customer.customerId",
                    Object[].class)
                    .setParameter("ids", ids)
                    .getResultList();
            for (Object[] row : bookingRows) {
                if (row[0] == null) continue;
                counts.bookingCounts.put((Integer) row[0], ((Number) row[1]).intValue());
            }

            List<Object[]> passRows = em.createQuery(
                    "SELECT p.customer.customerId, COUNT(p) FROM MonthlyPass p WHERE p.customer.customerId IN :ids GROUP BY p.customer.customerId",
                    Object[].class)
                    .setParameter("ids", ids)
                    .getResultList();
            for (Object[] row : passRows) {
                if (row[0] == null) continue;
                counts.passCounts.put((Integer) row[0], ((Number) row[1]).intValue());
            }
            return counts;
        } finally {
            em.close();
        }
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, AbstractQuery<?> query,
            Root<Customer> customer, DirectoryFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }

        if (filter.queryText != null && !filter.queryText.trim().isEmpty()) {
            String pattern = "%" + escapeLike(filter.queryText.trim().toLowerCase()) + "%";
            Expression<String> nameExpr = cb.lower(cb.coalesce(customer.<String>get("name"), cb.literal("")));
            Expression<String> emailExpr = cb.lower(cb.coalesce(customer.<String>get("email"), cb.literal("")));
            predicates.add(cb.or(
                    cb.like(nameExpr, pattern, '\\'),
                    cb.like(emailExpr, pattern, '\\')
            ));
        }

        if (filter.status != null && !filter.status.trim().isEmpty()) {
            predicates.add(cb.equal(cb.upper(customer.get("status")), filter.status.trim().toUpperCase()));
        }

        if (filter.startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(customer.<Date>get("createdAt"), filter.startDate));
        }
        if (filter.endExclusive != null) {
            predicates.add(cb.lessThan(customer.<Date>get("createdAt"), filter.endExclusive));
        }

        if (filter.minBookings != null) {
            Subquery<Long> bookingCount = query.subquery(Long.class);
            Root<Booking> booking = bookingCount.from(Booking.class);
            bookingCount.select(cb.count(booking));
            bookingCount.where(cb.equal(booking.get("customer"), customer));
            predicates.add(cb.ge(bookingCount, filter.minBookings.longValue()));
        }
        if (filter.minPasses != null) {
            Subquery<Long> passCount = query.subquery(Long.class);
            Root<MonthlyPass> pass = passCount.from(MonthlyPass.class);
            passCount.select(cb.count(pass));
            passCount.where(cb.equal(pass.get("customer"), customer));
            predicates.add(cb.ge(passCount, filter.minPasses.longValue()));
        }
        return predicates;
    }

    private static String escapeLike(String raw) {
        if (raw == null) return "";
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /* ── Authentication & Lockout Operations ─────────────────────────────────── */

    /**
     * Finds a customer by their exact email address (case-insensitive).
     *
     * @param email email address to search for
     * @return matching Customer entity or null if not found
     */
    public Customer findByEmail(String email) {
        if (email == null) return null;
        EntityManager em = getEntityManager();
        try {
            List<Customer> list = em.createQuery("SELECT c FROM Customer c WHERE LOWER(c.email) = LOWER(:email)", Customer.class)
                    .setParameter("email", email.trim())
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    /**
     * Finds a customer by their national ID or citizen identity card number.
     *
     * @param identityCard identity card number to search for
     * @return matching Customer entity or null if not found
     */
    public Customer findByIdentityCard(String identityCard) {
        if (identityCard == null) return null;
        EntityManager em = getEntityManager();
        try {
            List<Customer> list = em.createQuery("SELECT c FROM Customer c WHERE c.identityCard = :idCard", Customer.class)
                    .setParameter("idCard", identityCard.trim())
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        } finally {
            em.close();
        }
    }

    private List<Customer> findLoginCandidates(EntityManager em, String identifier) {
        String clean = identifier.trim();
        return em.createQuery("SELECT c FROM Customer c WHERE LOWER(c.email) = LOWER(:input)", Customer.class)
                .setParameter("input", clean)
                .getResultList();
    }

    /**
     * Verifies customer login credentials against email and plain-text password.
     * Enforces temporary lockout timer and active account status.
     *
     * @param identifier email entered by the customer
     * @param inputPlainPassword plain text password
     * @return the authenticated Customer entity if valid and active, or null
     */
    public Customer verifyCredentials(String identifier, String inputPlainPassword) {
        if (identifier == null || inputPlainPassword == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            List<Customer> candidates = findLoginCandidates(em, identifier);
            for (Customer customer : candidates) {
                String stored = customer.getPasswordHash();
                if (stored != null && PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    if (customer.getLockedUntil() != null && customer.getLockedUntil().after(new Date())) {
                        return null; // Account locked
                    }
                    if ("ACTIVE".equalsIgnoreCase(customer.getStatus())) {
                        return customer;
                    }
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /**
     * Returns the account status string only when the supplied password matches a customer record.
     * Identifies locked, suspended, or inactive accounts explicitly upon successful password match.
     *
     * @param identifier email
     * @param inputPlainPassword plain text password
     * @return account status string if password matches, or null
     */
    public String getStatusForValidCredentials(String identifier, String inputPlainPassword) {
        if (identifier == null || inputPlainPassword == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            List<Customer> candidates = findLoginCandidates(em, identifier);
            for (Customer customer : candidates) {
                String stored = customer.getPasswordHash();
                if (stored != null && PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    if (customer.getLockedUntil() != null && customer.getLockedUntil().after(new Date())) {
                        return "LOCKED";
                    }
                    return customer.getStatus() == null ? "" : customer.getStatus().trim().toUpperCase();
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /**
     * Records a failed login attempt against the customer account matching the identifier.
     * Triggers a temporary account lockout if failed attempts reach threshold.
     *
     * @param identifier email used in the login attempt
     */
    public void recordFailedLoginAttempt(String identifier) {
        if (identifier == null) return;
        EntityManager em = getEntityManager();
        try {
            List<Customer> candidates = findLoginCandidates(em, identifier);
            if (candidates.size() != 1) return;

            Customer customer = candidates.get(0);
            int attempts = (customer.getFailedAttempts() == null ? 0 : customer.getFailedAttempts()) + 1;
            int maxAttempts = getMaxFailedAttempts();

            em.getTransaction().begin();
            customer = em.merge(customer);
            customer.setFailedAttempts(attempts);
            if (attempts >= maxAttempts) {
                long lockoutMs = getLockoutDurationMillis();
                customer.setLockedUntil(new Date(System.currentTimeMillis() + lockoutMs));
            }
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        } finally {
            em.close();
        }
    }

    /**
     * Resets failed-attempt counter and clears lockout timer upon successful login.
     *
     * @param customer authenticated customer entity
     */
    public void resetFailedAttempts(Customer customer) {
        if (customer == null || customer.getCustomerId() == null) return;
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Customer persistent = em.find(Customer.class, customer.getCustomerId());
            if (persistent != null) {
                persistent.setFailedAttempts(0);
                persistent.setLockedUntil(null);
            }
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        } finally {
            em.close();
        }
    }

    private int getMaxFailedAttempts() {
        try {
            String val = JpaFactory.getSystemConfigController().getValue("LOGIN_MAX_FAILED_ATTEMPTS");
            if (val != null) {
                return Math.max(1, Integer.parseInt(val.trim()));
            }
        } catch (Exception e) { /* fall through */ }
        return 5;
    }

    private long getLockoutDurationMillis() {
        try {
            String val = JpaFactory.getSystemConfigController().getValue("LOGIN_LOCKOUT_MINUTES");
            if (val != null) {
                return Math.max(1, Long.parseLong(val.trim())) * 60_000L;
            }
        } catch (Exception e) { /* fall through */ }
        return 10L * 60_000L;
    }
}

