package dao;

import dao.exceptions.IllegalOrphanException;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Booking;
import dto.Customer;
import dto.MonthlyPass;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.criteria.AbstractQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;
import utils.JpaFactory;
import utils.PasswordUtils;

/**
 * JPA controller for managing {@link Customer} entity persistence.
 */
public class CustomerJpaController extends BaseJpaDao<Customer, Integer> {

    public CustomerJpaController(EntityManagerFactory emf) {
        super(emf, Customer.class);
    }

    public void create(Customer customer) throws PreexistingEntityException, Exception {
        try {
            persistEntity(customer);
        } catch (Exception ex) {
            if (customer.getCustomerId() != null && findCustomer(customer.getCustomerId()) != null) {
                throw new PreexistingEntityException("Customer " + customer + " already exists.", ex);
            }
            throw ex;
        }
    }

    public void edit(Customer customer) throws IllegalOrphanException, NonexistentEntityException, Exception {
        try {
            mergeEntity(customer);
        } catch (Exception ex) {
            Integer id = customer.getCustomerId();
            if (id == null || findCustomer(id) == null) {
                throw new NonexistentEntityException("The customer with id " + id + " no longer exists.");
            }
            throw ex;
        }
    }

    public Customer findCustomer(Integer id) {
        return findById(id);
    }

    public static class DirectoryFilter {
        public String queryText;
        public String status;
        public Date startDate;
        public Date endExclusive;
        public Integer minBookings;
        public Integer minPasses;
    }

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

    public int countDirectory(DirectoryFilter filter) {
        return withEm(em -> {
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
        });
    }

    public List<Customer> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Customer> cq = cb.createQuery(Customer.class);
            Root<Customer> customer = cq.from(Customer.class);
            cq.select(customer);
            List<Predicate> predicates = directoryPredicates(cb, cq, customer, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(customer.get("createdAt")), cb.desc(customer.get("customerId")));
            return em.createQuery(cq)
                    .setFirstResult(Math.max(0, firstResult))
                    .setMaxResults(Math.max(1, maxResults))
                    .getResultList();
        });
    }

    public ActivityCounts countActivityByCustomerIds(List<Integer> ids) {
        ActivityCounts counts = new ActivityCounts();
        if (ids == null || ids.isEmpty()) {
            return counts;
        }
        return withEm(em -> {
            for (Object[] row : em.createQuery(
                    "SELECT b.customer.customerId, COUNT(b) FROM Booking b WHERE b.customer.customerId IN :ids GROUP BY b.customer.customerId",
                    Object[].class).setParameter("ids", ids).getResultList()) {
                if (row[0] != null) counts.bookingCounts.put((Integer) row[0], toInt(row[1]));
            }
            for (Object[] row : em.createQuery(
                    "SELECT p.customer.customerId, COUNT(p) FROM MonthlyPass p WHERE p.customer.customerId IN :ids GROUP BY p.customer.customerId",
                    Object[].class).setParameter("ids", ids).getResultList()) {
                if (row[0] != null) counts.passCounts.put((Integer) row[0], toInt(row[1]));
            }
            return counts;
        });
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
            predicates.add(cb.or(cb.like(nameExpr, pattern, '\\'), cb.like(emailExpr, pattern, '\\')));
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

    public Customer findByEmail(String email) {
        if (email == null) return null;
        return queryFirst("SELECT c FROM Customer c WHERE LOWER(c.email) = LOWER(?1)", Customer.class, email.trim());
    }

    public Customer findByIdentityCard(String identityCard) {
        if (identityCard == null) return null;
        return queryFirst("SELECT c FROM Customer c WHERE c.identityCard = ?1", Customer.class, identityCard.trim());
    }

    private List<Customer> findLoginCandidates(EntityManager em, String identifier) {
        return queryList(em, "SELECT c FROM Customer c WHERE LOWER(c.email) = LOWER(?1)", Customer.class, identifier.trim());
    }

    public Customer verifyCredentials(String identifier, String inputPlainPassword) {
        if (identifier == null || inputPlainPassword == null) {
            return null;
        }
        return withEm(em -> {
            for (Customer customer : findLoginCandidates(em, identifier)) {
                String stored = customer.getPasswordHash();
                if (stored != null && PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    if (customer.getLockedUntil() != null && customer.getLockedUntil().after(new Date())) {
                        return null;
                    }
                    if ("ACTIVE".equalsIgnoreCase(customer.getStatus())) {
                        return customer;
                    }
                }
            }
            return null;
        });
    }

    public String getStatusForValidCredentials(String identifier, String inputPlainPassword) {
        if (identifier == null || inputPlainPassword == null) {
            return null;
        }
        return withEm(em -> {
            for (Customer customer : findLoginCandidates(em, identifier)) {
                String stored = customer.getPasswordHash();
                if (stored != null && PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    if (customer.getLockedUntil() != null && customer.getLockedUntil().after(new Date())) {
                        return "LOCKED";
                    }
                    return customer.getStatus() == null ? "" : customer.getStatus().trim().toUpperCase();
                }
            }
            return null;
        });
    }

    public void recordFailedLoginAttempt(String identifier) {
        if (identifier == null) return;
        try {
            inTxVoid(em -> {
                List<Customer> candidates = findLoginCandidates(em, identifier);
                if (candidates.size() != 1) return;
                Customer customer = em.merge(candidates.get(0));
                int attempts = (customer.getFailedAttempts() == null ? 0 : customer.getFailedAttempts()) + 1;
                customer.setFailedAttempts(attempts);
                if (attempts >= getMaxFailedAttempts()) {
                    customer.setLockedUntil(new Date(System.currentTimeMillis() + getLockoutDurationMillis()));
                }
            });
        } catch (Exception ignored) {
        }
    }

    public void resetFailedAttempts(Customer customer) {
        if (customer == null || customer.getCustomerId() == null) return;
        try {
            inTxVoid(em -> {
                Customer persistent = em.find(Customer.class, customer.getCustomerId());
                if (persistent != null) {
                    persistent.setFailedAttempts(0);
                    persistent.setLockedUntil(null);
                }
            });
        } catch (Exception ignored) {
        }
    }

    private int getMaxFailedAttempts() {
        try {
            String val = JpaFactory.get(SystemConfigJpaController.class).getValue("LOGIN_MAX_FAILED_ATTEMPTS");
            if (val != null) return Math.max(1, Integer.parseInt(val.trim()));
        } catch (Exception ignored) {
        }
        return 5;
    }

    private long getLockoutDurationMillis() {
        try {
            String val = JpaFactory.get(SystemConfigJpaController.class).getValue("LOGIN_LOCKOUT_MINUTES");
            if (val != null) return Math.max(1, Long.parseLong(val.trim())) * 60_000L;
        } catch (Exception ignored) {
        }
        return 10L * 60_000L;
    }
}
