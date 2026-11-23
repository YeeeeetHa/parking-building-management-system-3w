package dao;

import dto.Customer;
import dto.Vehicle;
import dto.VehicleOwnershipHistory;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManagerFactory;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;
import utils.InputValidator;

/**
 * JPA controller for managing {@link Vehicle} entity persistence.
 */
public class VehicleJpaController extends BaseJpaDao<Vehicle, Integer> {

    public VehicleJpaController(EntityManagerFactory emf) {
        super(emf, Vehicle.class);
    }

    public Vehicle findVehicle(Integer id) {
        return findById(id);
    }

    public List<Vehicle> findByCustomerId(Integer customerId) {
        return queryList("SELECT v FROM Vehicle v WHERE v.customerId.customerId = ?1", Vehicle.class, customerId);
    }

    public List<Vehicle> findByLicensePlates(List<String> licensePlates) {
        if (licensePlates == null || licensePlates.isEmpty()) {
            return Collections.emptyList();
        }
        return withEm(em -> em.createQuery("SELECT v FROM Vehicle v WHERE v.licensePlate IN :plates", Vehicle.class)
                .setParameter("plates", licensePlates)
                .getResultList());
    }

    @SuppressWarnings("unchecked")
    public Vehicle findRegisteredByPlate(String licensePlate) {
        String normalized = InputValidator.normalizePlate(licensePlate);
        if (normalized.isEmpty()) {
            return null;
        }
        return withEm(em -> {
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
        });
    }

    public static class DirectoryFilter {
        public String queryText;
        public String vehicleTypeName;
        public String ownership;
        public Date startDate;
        public Date endExclusive;
    }

    public static class DirectoryStats {
        public int total;
        public int cars;
        public int motorbikes;
        public int disputed;
    }

    public int countDirectory(DirectoryFilter filter) {
        return withEm(em -> {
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
        });
    }

    public List<Vehicle> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Vehicle> cq = cb.createQuery(Vehicle.class);
            Root<Vehicle> vehicle = cq.from(Vehicle.class);
            cq.select(vehicle);
            List<Predicate> predicates = directoryPredicates(cb, cq, vehicle, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(vehicle.get("createdAt")), cb.desc(vehicle.get("vehicleId")));
            return em.createQuery(cq)
                    .setFirstResult(Math.max(0, firstResult))
                    .setMaxResults(Math.max(1, maxResults))
                    .getResultList();
        });
    }

    public DirectoryStats loadDirectoryStats() {
        return withEm(em -> {
            DirectoryStats stats = new DirectoryStats();
            stats.total = toInt(querySingle(em, "SELECT COUNT(v) FROM Vehicle v", Long.class));
            stats.cars = toInt(querySingle(em,
                    "SELECT COUNT(v) FROM Vehicle v WHERE LOWER(COALESCE(v.vehicleTypeId.typeName, '')) LIKE '%car%' "
                    + "OR LOWER(COALESCE(v.vehicleTypeId.typeName, '')) LIKE '%sedan%' "
                    + "OR LOWER(COALESCE(v.vehicleTypeId.typeName, '')) LIKE '%suv%'", Long.class));
            stats.motorbikes = toInt(querySingle(em,
                    "SELECT COUNT(v) FROM Vehicle v WHERE LOWER(COALESCE(v.vehicleTypeId.typeName, '')) LIKE '%moto%' "
                    + "OR LOWER(COALESCE(v.vehicleTypeId.typeName, '')) LIKE '%bike%'", Long.class));
            stats.disputed = toInt(querySingle(em,
                    "SELECT COUNT(v) FROM Vehicle v WHERE EXISTS (SELECT 1 FROM VehicleOwnershipHistory h WHERE h.vehicle = v)",
                    Long.class));
            return stats;
        });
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
                    cb.like(ownerEmail, pattern, '\\')));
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
}
