package dao;

import dao.exceptions.NonexistentEntityException;
import dto.Customer;
import dto.MonthlyPass;
import dto.Paymentmethod;
import java.math.BigDecimal;
import java.util.ArrayList;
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
import service.VehicleService;

/**
 * JPA controller for managing {@link MonthlyPass} entity persistence.
 */
public class MonthlyPassJpaController extends BaseJpaDao<MonthlyPass, Integer> {

    public MonthlyPassJpaController(EntityManagerFactory emf) {
        super(emf, MonthlyPass.class);
    }

    public synchronized boolean createIfNotActive(MonthlyPass pass) {
        if (pass == null || pass.getLicensePlate() == null) {
            return false;
        }
        String cleanPlate = pass.getLicensePlate().trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        return inTx(em -> {
            List<Object[]> rows = nativeRows(em,
                    "SELECT TOP 1 pass_id FROM dbo.Monthly_pass WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(license_plate)),'-',''),' ',''),'.','')) = ? "
                    + "AND status IN ('ACTIVE','SUSPENDED','PENDING_PAYMENT') AND end_date >= GETDATE()",
                    cleanPlate);
            if (!rows.isEmpty()) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            em.persist(pass);
            return Boolean.TRUE;
        });
    }

    public void edit(MonthlyPass pass) throws NonexistentEntityException {
        try {
            mergeEntity(pass);
        } catch (Exception ex) {
            Integer id = pass.getPassId();
            if (id == null || findMonthlyPass(id) == null) {
                throw new NonexistentEntityException("The monthly pass with id " + id + " no longer exists.");
            }
            throw ex;
        }
    }

    public MonthlyPass findMonthlyPass(Integer id) {
        return findById(id);
    }

    public List<MonthlyPass> findByCustomerId(Integer customerId) {
        return queryList("SELECT m FROM MonthlyPass m WHERE m.customer.customerId = ?1 ORDER BY m.createdAt DESC",
                MonthlyPass.class, customerId);
    }

    public MonthlyPass findActiveByLicensePlate(String licensePlate) {
        if (licensePlate == null || licensePlate.trim().isEmpty()) {
            return null;
        }
        String cleanPlate = licensePlate.trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
        Date now = new Date();
        List<MonthlyPass> passes = queryList(
                "SELECT m FROM MonthlyPass m WHERE m.status = 'ACTIVE' AND m.startDate <= ?1 AND m.endDate >= ?2 ORDER BY m.endDate DESC",
                MonthlyPass.class, now, now);
        for (MonthlyPass pass : passes) {
            String storedPlate = pass.getLicensePlate() == null ? ""
                    : pass.getLicensePlate().trim().toUpperCase().replaceAll("[^A-Z0-9]", "");
            if (cleanPlate.equals(storedPlate)) {
                return pass;
            }
        }
        return null;
    }

    public MonthlyPass findByVnpayTxnRef(String txnRef) {
        if (txnRef == null || txnRef.trim().isEmpty()) {
            return null;
        }
        return queryFirst("SELECT m FROM MonthlyPass m WHERE m.vnpayTxnRef = ?1", MonthlyPass.class, txnRef.trim());
    }

    public boolean settleVnpay(String txnRef, BigDecimal returnedAmount) {
        Object[] passRow = inTx(em -> {
            Object[] row = nativeSingleRow(em,
                    "SELECT pass_id,price_paid,status FROM dbo.Monthly_pass WITH (UPDLOCK,HOLDLOCK) WHERE vnpay_txn_ref=?",
                    txnRef);
            if (row == null) {
                em.getTransaction().rollback();
                return null;
            }
            BigDecimal expected = toBigDecimal(row[1]);
            String status = toStr(row[2]);
            if (expected.compareTo(returnedAmount) != 0 || (!"PENDING_PAYMENT".equalsIgnoreCase(status)
                    && !"ACTIVE".equalsIgnoreCase(status) && !"PENDING_APPROVAL".equalsIgnoreCase(status))) {
                em.getTransaction().rollback();
                return null;
            }
            if ("PENDING_PAYMENT".equalsIgnoreCase(status)) {
                String plate = toStr(nativeScalar(em, "SELECT license_plate FROM dbo.Monthly_pass WHERE pass_id=?", row[0]));
                String targetStatus = VehicleService.getInstance().isPlateApproved(plate) ? "ACTIVE" : "PENDING_APPROVAL";
                nativeUpdate(em, "UPDATE dbo.Monthly_pass SET status=?,total_paid=price_paid WHERE pass_id=?",
                        targetStatus, row[0]);
            }
            return row;
        });
        if (passRow == null) {
            return false;
        }
        emf.getCache().evict(MonthlyPass.class, passRow[0]);
        return true;
    }

    public void failPendingVnpay(String txnRef) {
        nativeUpdate("UPDATE dbo.Monthly_pass SET status='CANCELLED',deactivation_reason=? "
                + "WHERE vnpay_txn_ref=? AND status='PENDING_PAYMENT'",
                "VNPay payment was not completed", txnRef);
    }

    public boolean settleVnpayRenewal(String txnRef, BigDecimal returnedAmount) {
        Object[] row = inTx(em -> {
            Object[] found = nativeSingleRow(em,
                    "SELECT renewal_id,pass_id,new_end_date,price_snapshot,status,payment_method_id "
                    + "FROM dbo.Monthly_pass_renewal WITH (UPDLOCK,HOLDLOCK) WHERE vnpay_txn_ref=?",
                    txnRef);
            if (found == null) {
                em.getTransaction().rollback();
                return null;
            }
            BigDecimal expected = toBigDecimal(found[3]);
            String renewalStatus = toStr(found[4]);
            if (expected.compareTo(returnedAmount) != 0) {
                em.getTransaction().rollback();
                return null;
            }
            if ("VERIFIED".equalsIgnoreCase(renewalStatus)) {
                return found;
            }
            if (!"PENDING".equalsIgnoreCase(renewalStatus)) {
                em.getTransaction().rollback();
                return null;
            }
            nativeUpdate(em,
                    "UPDATE dbo.Monthly_pass SET end_date=?,status='ACTIVE',last_renewal_price=?,"
                    + "total_paid=COALESCE(NULLIF(total_paid,0),price_paid)+?,renewal_count=renewal_count+1,"
                    + "last_renewed_at=GETDATE(),payment_method_id=? WHERE pass_id=?",
                    found[2], expected, expected, found[5], found[1]);
            nativeUpdate(em, "UPDATE dbo.Monthly_pass_renewal SET status='VERIFIED' WHERE renewal_id=?", found[0]);
            return found;
        });
        if (row == null) {
            return false;
        }
        emf.getCache().evict(MonthlyPass.class, row[1]);
        return true;
    }

    public void createPendingVnpayRenewal(Integer passId, Integer paymentMethodId, Date previousEnd,
            Date newEnd, BigDecimal price, String txnRef) {
        nativeUpdate(
                "INSERT INTO dbo.Monthly_pass_renewal "
                + "(pass_id,previous_end_date,new_end_date,price_snapshot,payment_method_id,revenue_source,status,vnpay_txn_ref) "
                + "VALUES (?,?,?,?,?,'MONTHLY_PASS','PENDING',?)",
                passId, previousEnd, newEnd, price, paymentMethodId, txnRef);
    }

    public void failPendingVnpayRenewal(String txnRef) {
        nativeUpdate("UPDATE dbo.Monthly_pass_renewal SET status='FAILED' WHERE vnpay_txn_ref=? AND status='PENDING'", txnRef);
    }

    public boolean renew(Integer passId, Integer paymentMethodId) {
        Boolean ok = inTx(em -> {
            Object[] row = nativeSingleRow(em,
                    "SELECT mp.end_date,mp.status,mpp.monthly_price,mp.payment_method_id "
                    + "FROM dbo.Monthly_pass mp WITH (UPDLOCK,HOLDLOCK) "
                    + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id=mp.plan_id WHERE mp.pass_id=?",
                    passId);
            if (row == null || "CANCELLED".equalsIgnoreCase(toStr(row[1]))) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }
            Date previousEnd = toDate(row[0]);
            long base = previousEnd != null && previousEnd.after(new Date())
                    ? previousEnd.getTime() : System.currentTimeMillis();
            Date newEnd = new Date(base + 30L * 86400_000L);
            BigDecimal price = toBigDecimal(row[2]);
            Integer method = paymentMethodId != null ? paymentMethodId : toNullableInt(row[3]);
            nativeUpdate(em,
                    "UPDATE dbo.Monthly_pass SET end_date=?,status='ACTIVE',last_renewal_price=?,"
                    + "total_paid=COALESCE(NULLIF(total_paid,0),price_paid)+?,renewal_count=renewal_count+1,"
                    + "last_renewed_at=GETDATE() WHERE pass_id=?",
                    newEnd, price, price, passId);
            nativeUpdate(em,
                    "INSERT INTO dbo.Monthly_pass_renewal "
                    + "(pass_id,previous_end_date,new_end_date,price_snapshot,payment_method_id,revenue_source,status) "
                    + "VALUES (?,?,?,?,?,'MONTHLY_PASS','VERIFIED')",
                    passId, previousEnd != null ? previousEnd : new Date(base), newEnd, price, method);
            return Boolean.TRUE;
        });
        if (!Boolean.TRUE.equals(ok)) {
            return false;
        }
        emf.getCache().evict(MonthlyPass.class, passId);
        return true;
    }

    public void updateStatusForExpiredPasses() {
        try {
            executeUpdate("UPDATE MonthlyPass m SET m.status = 'EXPIRED' WHERE m.status IN ('ACTIVE','SUSPENDED') AND m.endDate < ?1",
                    new Date());
        } catch (Exception ignored) {
        }
    }

    public static class DirectoryFilter {
        public String queryText;
        public String status;
        public String vehicleTypeName;
        public String paymentMethodName;
        public Date startDate;
        public Date endExclusive;
        public BigDecimal minPrice;
        public BigDecimal maxPrice;
    }

    public static class DirectoryStats {
        public int active;
        public BigDecimal revenue = BigDecimal.ZERO;
        public int total;
    }

    public int countDirectory(DirectoryFilter filter) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<MonthlyPass> pass = cq.from(MonthlyPass.class);
            cq.select(cb.count(pass));
            List<Predicate> predicates = directoryPredicates(cb, pass, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        });
    }

    public List<MonthlyPass> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<MonthlyPass> cq = cb.createQuery(MonthlyPass.class);
            Root<MonthlyPass> pass = cq.from(MonthlyPass.class);
            pass.fetch("customer", JoinType.LEFT);
            pass.fetch("plan", JoinType.LEFT);
            pass.fetch("vehicleType", JoinType.LEFT);
            pass.fetch("paymentMethod", JoinType.LEFT);
            cq.select(pass).distinct(true);
            List<Predicate> predicates = directoryPredicates(cb, pass, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(pass.get("createdAt")), cb.desc(pass.get("passId")));
            return em.createQuery(cq)
                    .setFirstResult(Math.max(0, firstResult))
                    .setMaxResults(Math.max(1, maxResults))
                    .getResultList();
        });
    }

    public DirectoryStats loadDirectoryStats() {
        return withEm(em -> {
            DirectoryStats stats = new DirectoryStats();
            stats.total = toInt(querySingle(em, "SELECT COUNT(m) FROM MonthlyPass m", Long.class));
            stats.active = toInt(querySingle(em,
                    "SELECT COUNT(m) FROM MonthlyPass m WHERE UPPER(COALESCE(m.status, '')) = 'ACTIVE'", Long.class));
            BigDecimal revenue = querySingle(em,
                    "SELECT COALESCE(SUM(COALESCE(m.totalPaid, m.pricePaid, 0)), 0) FROM MonthlyPass m",
                    BigDecimal.class);
            stats.revenue = revenue == null ? BigDecimal.ZERO : revenue;
            return stats;
        });
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, Root<MonthlyPass> pass, DirectoryFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }
        if (filter.queryText != null && !filter.queryText.trim().isEmpty()) {
            String pattern = "%" + escapeLike(filter.queryText.trim().toLowerCase(Locale.ROOT)) + "%";
            Join<MonthlyPass, Customer> owner = pass.join("customer", JoinType.LEFT);
            Expression<String> passCode = cb.lower(cb.coalesce(pass.<String>get("passCode"), cb.literal("")));
            Expression<String> plate = cb.lower(cb.coalesce(pass.<String>get("licensePlate"), cb.literal("")));
            Expression<String> ownerName = cb.lower(cb.coalesce(owner.<String>get("name"), cb.literal("")));
            Expression<String> ownerEmail = cb.lower(cb.coalesce(owner.<String>get("email"), cb.literal("")));
            predicates.add(cb.or(
                    cb.like(passCode, pattern, '\\'),
                    cb.like(plate, pattern, '\\'),
                    cb.like(ownerName, pattern, '\\'),
                    cb.like(ownerEmail, pattern, '\\')));
        }
        if (filter.status != null && !filter.status.trim().isEmpty()) {
            predicates.add(cb.equal(
                    cb.upper(cb.coalesce(pass.<String>get("status"), cb.literal(""))),
                    filter.status.trim().toUpperCase(Locale.ROOT)));
        }
        if (filter.vehicleTypeName != null && !filter.vehicleTypeName.trim().isEmpty()) {
            predicates.add(cb.equal(
                    cb.lower(cb.coalesce(pass.get("vehicleType").<String>get("typeName"), cb.literal(""))),
                    filter.vehicleTypeName.trim().toLowerCase(Locale.ROOT)));
        }
        if (filter.paymentMethodName != null && !filter.paymentMethodName.trim().isEmpty()) {
            Join<MonthlyPass, Paymentmethod> method = pass.join("paymentMethod", JoinType.LEFT);
            predicates.add(cb.equal(
                    cb.lower(cb.coalesce(method.<String>get("methodName"), cb.literal(""))),
                    filter.paymentMethodName.trim().toLowerCase(Locale.ROOT)));
        }
        if (filter.startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(pass.<Date>get("startDate"), filter.startDate));
        }
        if (filter.endExclusive != null) {
            predicates.add(cb.lessThan(pass.<Date>get("endDate"), filter.endExclusive));
        }
        if (filter.minPrice != null) {
            predicates.add(cb.greaterThanOrEqualTo(pass.<BigDecimal>get("pricePaid"), filter.minPrice));
        }
        if (filter.maxPrice != null) {
            predicates.add(cb.lessThanOrEqualTo(pass.<BigDecimal>get("pricePaid"), filter.maxPrice));
        }
        return predicates;
    }
}
