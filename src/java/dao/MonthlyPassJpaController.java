package dao;

import constants.SQLCommands;
import dao.exceptions.NonexistentEntityException;
import dto.Customer;
import dto.MonthlyPass;
import dto.MonthlyPassRenewal;
import dto.Payment;
import dto.Paymentmethod;
import dto.Vehicle;
import dto.Vehicletype;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Subquery;
import service.VehicleService;

/**
 * JPA controller for managing {@link MonthlyPass} entity persistence.
 */
public class MonthlyPassJpaController extends BaseJpaDao<MonthlyPass, Integer> {

    private static final String NORM_PLATE =
            "UPPER(REPLACE(REPLACE(REPLACE(BTRIM(%s),'-',''),' ',''),'.',''))";

    public MonthlyPassJpaController(EntityManagerFactory emf) {
        super(emf, MonthlyPass.class);
    }

    public synchronized boolean createIfNotActive(MonthlyPass pass) {
        if (pass == null || pass.getLicensePlate() == null) {
            return false;
        }
        String cleanPlate = pass.getLicensePlate().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return inTx(em -> {
            List<Object[]> rows = nativeRows(em,
                    "SELECT mp.pass_id FROM monthly_pass mp "
                    + "JOIN vehicle v ON v.vehicle_id = mp.vehicle_id "
                    + "WHERE " + String.format(NORM_PLATE, "v.license_plate") + " = ? "
                    + "AND mp.status IN ('ACTIVE','SUSPENDED','PENDING_PAYMENT') "
                    + "AND mp.end_date >= CURRENT_DATE FOR UPDATE OF mp",
                    cleanPlate);
            if (!rows.isEmpty()) {
                em.getTransaction().rollback();
                return Boolean.FALSE;
            }

            Customer customer = pass.getCustomer();
            if (customer != null && customer.getCustomerId() != null) {
                customer = em.getReference(Customer.class, customer.getCustomerId());
                pass.setCustomer(customer);
            }
            if (pass.getVehicle() == null) {
                Vehicle vehicle = resolveOrCreateVehicle(em, customer, pass.getVehicleType(), pass.getLicensePlate());
                pass.setVehicle(vehicle);
            }
            if (pass.getStatus() == null || pass.getStatus().trim().isEmpty()) {
                pass.setStatus("ACTIVE");
            } else {
                pass.setStatus(pass.getStatus().trim().toUpperCase(Locale.ROOT));
            }
            if (pass.getCreatedAt() == null) {
                pass.setCreatedAt(new Date());
            }

            em.persist(pass);
            em.flush();

            BigDecimal initialPrice = pass.getPricePaid();
            MonthlyPassRenewal term1 = new MonthlyPassRenewal();
            term1.setPass(pass);
            term1.setPreviousEndDate(null);
            term1.setNewEndDate(pass.getEndDate());
            term1.setPriceSnapshot(initialPrice != null ? initialPrice : BigDecimal.ZERO);
            term1.setCreatedAt(new Date());
            em.persist(term1);
            em.flush();

            Paymentmethod method = resolvePaymentMethodEntity(em, pass.getPaymentMethod());
            Payment payment = new Payment();
            payment.setPassRenewal(term1);
            payment.setPaymentMethodId(method);
            payment.setRevenueSource("MONTHLY_PASS");
            payment.setTransactionType("CHARGE");
            payment.setVnpayTxnRef(pass.getVnpayTxnRef());
            payment.setBaseFee(term1.getPriceSnapshot());
            payment.setStatus("PENDING_PAYMENT".equalsIgnoreCase(pass.getStatus()) ? "PENDING" : "VERIFIED");
            payment.setPaymentTime(new Date());
            payment.setNote("Monthly pass initial purchase");
            em.persist(payment);

            return Boolean.TRUE;
        });
    }

    public MonthlyPass updateLicensePlate(Integer passId, String newPlate) {
        if (passId == null || newPlate == null || newPlate.trim().isEmpty()) {
            return null;
        }
        inTxVoid(em -> {
            MonthlyPass pass = em.find(MonthlyPass.class, passId);
            if (pass == null) {
                return;
            }
            Vehicle newVehicle = resolveOrCreateVehicle(em, pass.getCustomer(), pass.getVehicleType(), newPlate);
            pass.setVehicle(newVehicle);
            em.merge(pass);
        });
        emf.getCache().evict(MonthlyPass.class, passId);
        return findMonthlyPass(passId);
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
        return withEm(em -> {
            MonthlyPass pass = em.find(MonthlyPass.class, id);
            if (pass != null) {
                hydrateSinglePass(em, pass);
            }
            return pass;
        });
    }

    public List<MonthlyPass> findByCustomerId(Integer customerId) {
        return withEm(em -> {
            List<MonthlyPass> list = em.createQuery(
                    "SELECT DISTINCT m FROM MonthlyPass m "
                    + "JOIN FETCH m.vehicle v LEFT JOIN FETCH v.vehicleTypeId "
                    + "JOIN FETCH m.plan p LEFT JOIN FETCH p.vehicleType "
                    + "WHERE m.customer.customerId = ?1 ORDER BY m.createdAt DESC",
                    MonthlyPass.class)
                    .setParameter(1, customerId)
                    .getResultList();
            hydratePasses(em, list);
            return list;
        });
    }

    public MonthlyPass findActiveByLicensePlate(String licensePlate) {
        if (licensePlate == null || licensePlate.trim().isEmpty()) {
            return null;
        }
        String cleanPlate = licensePlate.trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        return withEm(em -> {
            Date now = new Date();
            List<MonthlyPass> passes = em.createQuery(
                    "SELECT m FROM MonthlyPass m JOIN FETCH m.vehicle v LEFT JOIN FETCH v.vehicleTypeId "
                    + "JOIN FETCH m.plan WHERE m.status = 'ACTIVE' AND m.startDate <= ?1 AND m.endDate >= ?2 "
                    + "ORDER BY m.endDate DESC",
                    MonthlyPass.class)
                    .setParameter(1, now)
                    .setParameter(2, now)
                    .getResultList();
            for (MonthlyPass pass : passes) {
                String storedPlate = pass.getLicensePlate() == null ? ""
                        : pass.getLicensePlate().trim().toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
                if (cleanPlate.equals(storedPlate)) {
                    hydrateSinglePass(em, pass);
                    return pass;
                }
            }
            return null;
        });
    }

    public MonthlyPass findByVnpayTxnRef(String txnRef) {
        if (txnRef == null || txnRef.trim().isEmpty()) {
            return null;
        }
        return withEm(em -> {
            List<MonthlyPass> rows = em.createQuery(
                    "SELECT m FROM Payment p JOIN p.passRenewal r JOIN r.pass m "
                    + "JOIN FETCH m.customer JOIN FETCH m.vehicle v LEFT JOIN FETCH v.vehicleTypeId "
                    + "JOIN FETCH m.plan "
                    + "WHERE p.vnpayTxnRef = ?1 ORDER BY p.paymentId DESC",
                    MonthlyPass.class)
                    .setParameter(1, txnRef.trim())
                    .setMaxResults(1)
                    .getResultList();
            if (rows.isEmpty()) {
                return null;
            }
            MonthlyPass pass = rows.get(0);
            hydrateSinglePass(em, pass);
            return pass;
        });
    }

    public boolean settleVnpay(String txnRef, BigDecimal returnedAmount) {
        Object[] passRow = inTx(em -> {
            Object[] row = nativeSingleRow(em,
                    "SELECT p.payment_id, mp.pass_id, p.net_amount, mp.status, v.license_plate "
                    + "FROM payment p "
                    + "JOIN monthly_pass_renewal r ON r.renewal_id = p.pass_renewal_id "
                    + "JOIN monthly_pass mp ON mp.pass_id = r.pass_id "
                    + "JOIN vehicle v ON v.vehicle_id = mp.vehicle_id "
                    + "WHERE p.vnpay_txn_ref = ? AND p.transaction_type = 'CHARGE' "
                    + "FOR UPDATE OF mp, p",
                    txnRef);
            if (row == null) {
                em.getTransaction().rollback();
                return null;
            }
            BigDecimal expected = toBigDecimal(row[2]);
            String status = toStr(row[3]);
            if (expected.compareTo(returnedAmount) != 0 || (!"PENDING_PAYMENT".equalsIgnoreCase(status)
                    && !"ACTIVE".equalsIgnoreCase(status) && !"PENDING_APPROVAL".equalsIgnoreCase(status))) {
                em.getTransaction().rollback();
                return null;
            }
            nativeUpdate(em,
                    "UPDATE payment SET status = 'VERIFIED', payment_time = LOCALTIMESTAMP(0) WHERE payment_id = ?",
                    row[0]);
            if ("PENDING_PAYMENT".equalsIgnoreCase(status)) {
                String plate = toStr(row[4]);
                String targetStatus = VehicleService.getInstance().isPlateApproved(plate) ? "ACTIVE" : "PENDING_APPROVAL";
                nativeUpdate(em, "UPDATE monthly_pass SET status = ? WHERE pass_id = ?", targetStatus, row[1]);
            }
            return row;
        });
        if (passRow == null) {
            return false;
        }
        emf.getCache().evict(MonthlyPass.class, passRow[1]);
        return true;
    }

    public void failPendingVnpay(String txnRef) {
        inTxVoid(em -> {
            List<Object[]> rows = nativeRows(em,
                    "SELECT mp.pass_id, p.payment_id FROM payment p "
                    + "JOIN monthly_pass_renewal r ON r.renewal_id = p.pass_renewal_id "
                    + "JOIN monthly_pass mp ON mp.pass_id = r.pass_id "
                    + "WHERE p.vnpay_txn_ref = ? AND UPPER(BTRIM(mp.status)) = 'PENDING_PAYMENT'",
                    txnRef);
            for (Object[] r : rows) {
                nativeUpdate(em, "UPDATE payment SET status = 'FAILED' WHERE payment_id = ?", r[1]);
                nativeUpdate(em,
                        "UPDATE monthly_pass SET status = 'CANCELLED', deactivation_reason = ? WHERE pass_id = ?",
                        "VNPay payment was not completed", r[0]);
            }
        });
    }

    public boolean settleVnpayRenewal(String txnRef, BigDecimal returnedAmount) {
        Object[] row = inTx(em -> {
            Object[] found = nativeSingleRow(em,
                    "SELECT r.renewal_id, r.pass_id, r.new_end_date, r.price_snapshot, p.status, p.payment_id "
                    + "FROM payment p "
                    + "JOIN monthly_pass_renewal r ON r.renewal_id = p.pass_renewal_id "
                    + "WHERE p.vnpay_txn_ref = ? AND p.transaction_type = 'CHARGE' FOR UPDATE OF p, r",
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
                    "UPDATE monthly_pass SET end_date = ?, status = 'ACTIVE' WHERE pass_id = ?",
                    found[2], found[1]);
            nativeUpdate(em,
                    "UPDATE payment SET status = 'VERIFIED', payment_time = LOCALTIMESTAMP(0) WHERE payment_id = ?",
                    found[5]);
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
        inTxVoid(em -> {
            Integer renewalId = toNullableInt(nativeScalar(em,
                    "INSERT INTO monthly_pass_renewal (pass_id, previous_end_date, new_end_date, price_snapshot, created_at) "
                    + "VALUES (?, ?, ?, ?, LOCALTIMESTAMP(0)) RETURNING renewal_id",
                    passId, previousEnd, newEnd, price));
            Integer methodId = paymentMethodId != null ? paymentMethodId : resolveDefaultMethodId(em, "VNPay");
            nativeUpdate(em,
                    "INSERT INTO payment (pass_renewal_id, payment_method_id, revenue_source, transaction_type, "
                    + "vnpay_txn_ref, base_fee, status, note) "
                    + "VALUES (?, ?, 'MONTHLY_PASS', 'CHARGE', ?, ?, 'PENDING', 'Monthly pass VNPay renewal')",
                    renewalId, methodId, txnRef, price);
        });
    }

    public void failPendingVnpayRenewal(String txnRef) {
        nativeUpdate(
                "UPDATE payment SET status = 'FAILED' "
                + "WHERE vnpay_txn_ref = ? AND pass_renewal_id IS NOT NULL AND UPPER(BTRIM(status)) = 'PENDING'",
                txnRef);
    }

    public boolean renew(Integer passId, Integer paymentMethodId) {
        Boolean ok = inTx(em -> {
            Object[] row = nativeSingleRow(em,
                    "SELECT mp.end_date, mp.status, mpp.monthly_price "
                    + "FROM monthly_pass mp "
                    + "JOIN monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                    + "WHERE mp.pass_id = ? FOR UPDATE OF mp",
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
            Integer methodId = paymentMethodId != null ? paymentMethodId : resolveDefaultMethodId(em, "Cash");

            nativeUpdate(em, "UPDATE monthly_pass SET end_date = ?, status = 'ACTIVE' WHERE pass_id = ?",
                    newEnd, passId);
            Integer renewalId = toNullableInt(nativeScalar(em,
                    "INSERT INTO monthly_pass_renewal (pass_id, previous_end_date, new_end_date, price_snapshot, created_at) "
                    + "VALUES (?, ?, ?, ?, LOCALTIMESTAMP(0)) RETURNING renewal_id",
                    passId, previousEnd != null ? previousEnd : new Date(base), newEnd, price));
            nativeUpdate(em,
                    "INSERT INTO payment (pass_renewal_id, payment_method_id, revenue_source, transaction_type, "
                    + "base_fee, status, payment_time, note) "
                    + "VALUES (?, ?, 'MONTHLY_PASS', 'CHARGE', ?, 'VERIFIED', LOCALTIMESTAMP(0), 'Monthly pass renewed')",
                    renewalId, methodId, price);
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
            List<Predicate> predicates = directoryPredicates(cb, cq, pass, filter);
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
            pass.fetch("vehicle", JoinType.LEFT).fetch("vehicleTypeId", JoinType.LEFT);
            pass.fetch("plan", JoinType.LEFT).fetch("vehicleType", JoinType.LEFT);
            cq.select(pass).distinct(true);
            List<Predicate> predicates = directoryPredicates(cb, cq, pass, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(pass.get("createdAt")), cb.desc(pass.get("passId")));
            List<MonthlyPass> results = em.createQuery(cq)
                    .setFirstResult(Math.max(0, firstResult))
                    .setMaxResults(Math.max(1, maxResults))
                    .getResultList();
            hydratePasses(em, results);
            return results;
        });
    }

    public DirectoryStats loadDirectoryStats() {
        return withEm(em -> {
            DirectoryStats stats = new DirectoryStats();
            stats.total = toInt(querySingle(em, "SELECT COUNT(m) FROM MonthlyPass m", Long.class));
            stats.active = toInt(querySingle(em,
                    "SELECT COUNT(m) FROM MonthlyPass m WHERE UPPER(COALESCE(m.status, '')) = 'ACTIVE'", Long.class));
            Object revObj = nativeScalar(em,
                    "SELECT COALESCE(SUM(mpr.price_snapshot), 0) "
                    + "FROM monthly_pass_renewal mpr "
                    + "LEFT JOIN payment p ON p.pass_renewal_id = mpr.renewal_id "
                    + "WHERE p.payment_id IS NULL OR UPPER(BTRIM(p.status)) IN ('PAID','COLLECTED','VERIFIED')");
            stats.revenue = toBigDecimal(revObj);
            return stats;
        });
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, CriteriaQuery<?> cq,
            Root<MonthlyPass> pass, DirectoryFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }
        if (filter.queryText != null && !filter.queryText.trim().isEmpty()) {
            String pattern = "%" + escapeLike(filter.queryText.trim().toLowerCase(Locale.ROOT)) + "%";
            Join<MonthlyPass, Customer> owner = pass.join("customer", JoinType.LEFT);
            Join<MonthlyPass, Vehicle> vehicle = pass.join("vehicle", JoinType.LEFT);
            Expression<String> passCode = cb.lower(cb.coalesce(pass.<String>get("passCode"), cb.literal("")));
            Expression<String> plate = cb.lower(cb.coalesce(vehicle.<String>get("licensePlate"), cb.literal("")));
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
            Join<MonthlyPass, Vehicle> vehicle = pass.join("vehicle", JoinType.LEFT);
            predicates.add(cb.equal(
                    cb.lower(cb.coalesce(vehicle.get("vehicleTypeId").<String>get("typeName"), cb.literal(""))),
                    filter.vehicleTypeName.trim().toLowerCase(Locale.ROOT)));
        }
        if (filter.paymentMethodName != null && !filter.paymentMethodName.trim().isEmpty()) {
            Subquery<Integer> sub = cq.subquery(Integer.class);
            Root<Payment> pRoot = sub.from(Payment.class);
            sub.select(cb.literal(1));
            sub.where(
                    cb.equal(pRoot.get("passRenewal").get("pass"), pass),
                    cb.equal(
                            cb.lower(cb.coalesce(pRoot.get("paymentMethodId").<String>get("methodName"), cb.literal(""))),
                            filter.paymentMethodName.trim().toLowerCase(Locale.ROOT)));
            predicates.add(cb.exists(sub));
        }
        if (filter.startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(pass.<Date>get("startDate"), filter.startDate));
        }
        if (filter.endExclusive != null) {
            predicates.add(cb.lessThan(pass.<Date>get("endDate"), filter.endExclusive));
        }
        if (filter.minPrice != null) {
            predicates.add(cb.greaterThanOrEqualTo(pass.get("plan").<BigDecimal>get("monthlyPrice"), filter.minPrice));
        }
        if (filter.maxPrice != null) {
            predicates.add(cb.lessThanOrEqualTo(pass.get("plan").<BigDecimal>get("monthlyPrice"), filter.maxPrice));
        }
        return predicates;
    }

    private void hydrateSinglePass(EntityManager em, MonthlyPass pass) {
        if (pass != null) {
            List<MonthlyPass> singleton = new ArrayList<MonthlyPass>(1);
            singleton.add(pass);
            hydratePasses(em, singleton);
        }
    }

    private void hydratePasses(EntityManager em, List<MonthlyPass> passes) {
        if (passes == null || passes.isEmpty()) {
            return;
        }
        List<Integer> passIds = new ArrayList<Integer>(passes.size());
        for (MonthlyPass p : passes) {
            if (p.getPassId() != null) {
                passIds.add(p.getPassId());
            }
        }
        if (passIds.isEmpty()) {
            return;
        }

        List<MonthlyPassRenewal> renewals = em.createQuery(
                "SELECT r FROM MonthlyPassRenewal r WHERE r.pass.passId IN :ids ORDER BY r.pass.passId, r.createdAt ASC, r.renewalId ASC",
                MonthlyPassRenewal.class)
                .setParameter("ids", passIds)
                .getResultList();
        Map<Integer, List<MonthlyPassRenewal>> byPass = new HashMap<Integer, List<MonthlyPassRenewal>>();
        List<Integer> renewalIds = new ArrayList<Integer>(renewals.size());
        for (MonthlyPassRenewal r : renewals) {
            Integer pid = r.getPass().getPassId();
            byPass.computeIfAbsent(pid, k -> new ArrayList<MonthlyPassRenewal>()).add(r);
            if (r.getRenewalId() != null) {
                renewalIds.add(r.getRenewalId());
            }
        }

        Map<Integer, Payment> latestPaymentByPass = new HashMap<Integer, Payment>();
        if (!renewalIds.isEmpty()) {
            List<Payment> payments = em.createQuery(
                    "SELECT p FROM Payment p JOIN FETCH p.paymentMethodId WHERE p.passRenewal.renewalId IN :rids ORDER BY p.paymentId ASC",
                    Payment.class)
                    .setParameter("rids", renewalIds)
                    .getResultList();
            for (Payment p : payments) {
                if (p.getPassRenewal() != null && p.getPassRenewal().getPass() != null) {
                    latestPaymentByPass.put(p.getPassRenewal().getPass().getPassId(), p);
                }
            }
        }

        for (MonthlyPass mp : passes) {
            if (mp.getVehicle() != null) {
                mp.setLicensePlate(mp.getVehicle().getLicensePlate());
                mp.setVehicleType(mp.getVehicle().getVehicleTypeId());
            }
            List<MonthlyPassRenewal> list = byPass.get(mp.getPassId());
            if (list != null && !list.isEmpty()) {
                mp.setRenewals(list);
                MonthlyPassRenewal first = list.get(0);
                MonthlyPassRenewal last = list.get(list.size() - 1);
                mp.setPricePaid(first.getPriceSnapshot());
                BigDecimal sum = BigDecimal.ZERO;
                for (MonthlyPassRenewal r : list) {
                    if (r.getPriceSnapshot() != null) {
                        sum = sum.add(r.getPriceSnapshot());
                    }
                }
                mp.setTotalPaid(sum);
                mp.setRenewalCount(Math.max(0, list.size() - 1));
                if (list.size() > 1) {
                    mp.setLastRenewalPrice(last.getPriceSnapshot());
                    mp.setLastRenewedAt(last.getCreatedAt());
                }
            }
            Payment lp = latestPaymentByPass.get(mp.getPassId());
            if (lp != null) {
                mp.setPaymentMethod(lp.getPaymentMethodId());
                if (lp.getVnpayTxnRef() != null) {
                    mp.setVnpayTxnRef(lp.getVnpayTxnRef());
                }
            }
        }
    }

    private Vehicle resolveOrCreateVehicle(EntityManager em, Customer customer, Vehicletype type, String rawPlate) {
        String normPlate = rawPlate == null ? "" : rawPlate.trim().toUpperCase(Locale.ROOT);
        Integer existingId = toNullableInt(nativeScalar(em,
                "SELECT vehicle_id FROM vehicle WHERE "
                + String.format(NORM_PLATE, "license_plate") + " = " + String.format(NORM_PLATE, "CAST(? AS varchar)")
                + " LIMIT 1 FOR UPDATE",
                normPlate));
        if (existingId != null) {
            return em.getReference(Vehicle.class, existingId);
        }
        int typeId = type != null && type.getVehicleTypeId() != null ? type.getVehicleTypeId() : 1;
        Integer custId = customer != null ? customer.getCustomerId() : null;
        int newVehId = toInt(nativeScalar(em,
                "INSERT INTO vehicle (customer_id, vehicle_type_id, license_plate, created_at) "
                + "VALUES (?, ?, ?, LOCALTIMESTAMP(0)) RETURNING vehicle_id",
                custId, typeId, normPlate));
        return em.getReference(Vehicle.class, newVehId);
    }

    private Paymentmethod resolvePaymentMethodEntity(EntityManager em, Paymentmethod provided) {
        if (provided != null && provided.getPaymentMethodId() != null) {
            return em.getReference(Paymentmethod.class, provided.getPaymentMethodId());
        }
        String name = provided != null && provided.getMethodName() != null ? provided.getMethodName() : "Cash";
        Integer id = resolveDefaultMethodId(em, name);
        return em.getReference(Paymentmethod.class, id);
    }

    private Integer resolveDefaultMethodId(EntityManager em, String methodName) {
        String norm = "VNPay".equalsIgnoreCase(methodName) ? "VNPay"
                : ("Monthly Pass".equalsIgnoreCase(methodName) || "MonthlyPass".equalsIgnoreCase(methodName)
                ? "Monthly Pass" : "Cash");
        Integer existing = toNullableInt(nativeScalar(em, SQLCommands.PAYMENT_METHOD_ID_BY_NAME_NATIVE, norm));
        if (existing != null) {
            return existing;
        }
        return toInt(nativeScalar(em, SQLCommands.PAYMENT_INSERT_METHOD_NATIVE, norm));
    }
}
