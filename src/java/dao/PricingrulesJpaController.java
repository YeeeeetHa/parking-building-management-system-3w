package dao;

import constants.SQLCommands;
import dao.exceptions.PreexistingEntityException;
import dto.Pricingrules;
import dto.Vehicletype;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;
import utils.FeeCalculator;

/**
 * JPA controller for {@link Pricingrules} ({@code pricing_rule}).
 */
public class PricingrulesJpaController extends BaseJpaDao<Pricingrules, Integer> {

    public PricingrulesJpaController(EntityManagerFactory emf) {
        super(emf, Pricingrules.class);
    }

    public void create(Pricingrules pricingrules) throws PreexistingEntityException, Exception {
        try {
            inTxVoid(em -> {
                if (pricingrules.getVehicleTypeId() != null && pricingrules.getVehicleTypeId().getVehicleTypeId() != null) {
                    pricingrules.setVehicleTypeId(em.getReference(Vehicletype.class, pricingrules.getVehicleTypeId().getVehicleTypeId()));
                }
                if (pricingrules.getRoundingMinutes() == null || pricingrules.getRoundingMinutes().intValue() <= 0) {
                    pricingrules.setRoundingMinutes(60);
                }
                if (pricingrules.getEffectiveFrom() == null) {
                    pricingrules.setEffectiveFrom(new Date());
                }
                if (pricingrules.getEffectiveTo() == null || pricingrules.getEffectiveTo().before(pricingrules.getEffectiveFrom())) {
                    pricingrules.setEffectiveTo(java.sql.Date.valueOf("2099-12-31"));
                }
                if (pricingrules.getCreatedAt() == null) {
                    pricingrules.setCreatedAt(new Date());
                }
                em.persist(pricingrules);
            });
        } catch (Exception ex) {
            if (pricingrules.getRuleId() != null && findPricingrules(pricingrules.getRuleId()) != null) {
                throw new PreexistingEntityException("Pricingrules " + pricingrules + " already exists.", ex);
            }
            throw ex;
        }
    }

    public List<Pricingrules> findPricingrulesEntities() {
        return findAllEntities();
    }

    public Pricingrules findPricingrules(Integer id) {
        return findById(id);
    }

    public List<Pricingrules> listForAdmin() {
        return queryList(SQLCommands.PRICING_RULE_LIST, Pricingrules.class);
    }

    public List<Pricingrules> listActive() {
        return queryList(SQLCommands.PRICING_RULE_LIST_ACTIVE, Pricingrules.class);
    }

    public RevisionResult reviseRuleAndVehicleInfo(Integer ruleId, Integer vehicleTypeId,
            BigDecimal firstHourPrice, BigDecimal nextHourPrice, BigDecimal maxDailyPrice,
            boolean active, String description) {
        RevisionResult result = inTx(em -> {
            Pricingrules rule = em.find(Pricingrules.class, ruleId);
            Vehicletype type = em.find(Vehicletype.class, vehicleTypeId);
            if (rule == null || type == null) {
                em.getTransaction().rollback();
                return null;
            }
            BigDecimal first = nonNegative(firstHourPrice);
            BigDecimal next = nonNegative(nextHourPrice);
            BigDecimal cap = nonNegative(maxDailyPrice);
            boolean economicChange = !type.equals(rule.getVehicleTypeId())
                    || !sameMoney(first, rule.getFirstHourPrice())
                    || !sameMoney(next, rule.getNextHourPrice())
                    || !sameMoney(cap, rule.getMaxDailyPrice());

            boolean revised = false;
            if (economicChange) {
                Date today = new Date();
                rule.setEffectiveFrom(today);
                if (rule.getEffectiveTo() == null || rule.getEffectiveTo().before(today)) {
                    rule.setEffectiveTo(java.sql.Date.valueOf("2099-12-31"));
                }
                rule.setFirstHourPrice(first);
                rule.setNextHourPrice(next);
                rule.setMaxDailyPrice(cap);
                rule.setRevisionNo(Math.max(1, rule.getRevisionNo()) + 1);
                rule.setCreatedAt(today);
                revised = true;
            }
            rule.setIsActive(active);
            em.merge(rule);
            type.setDescription(description);
            em.merge(type);
            return new RevisionResult(rule.getRuleId(), ruleId, rule.getRevisionNo(), revised);
        });
        if (result != null && emf.getCache() != null) {
            emf.getCache().evict(Pricingrules.class);
        }
        return result;
    }

    public FeeBreakdown calculateFee(int vehicleTypeId, Date entryTime, Date exitTime, Date targetTime,
            SystemConfigJpaController configDao) {
        LocalDateTime entry = toLocal(entryTime != null ? entryTime : new Date());
        LocalDateTime exit = toLocal(exitTime != null ? exitTime : new Date());
        if (!exit.isAfter(entry)) {
            exit = entry.plusHours(1);
        }

        Pricingrules rule = findApplicableRule(vehicleTypeId, entry);
        BigDecimal firstHour = rule != null && rule.getFirstHourPrice() != null
                ? rule.getFirstHourPrice() : fallbackPrice(vehicleTypeId);
        BigDecimal nextHour = rule != null && rule.getNextHourPrice() != null
                ? rule.getNextHourPrice() : firstHour;
        BigDecimal dailyCap = rule != null && rule.getMaxDailyPrice() != null
                ? rule.getMaxDailyPrice() : firstHour.add(nextHour.multiply(BigDecimal.valueOf(23L)));

        BigDecimal minFee = readMoneyConfig(configDao, "MIN_PARKING_FEE", BigDecimal.ZERO);
        BigDecimal overduePerHour = readMoneyConfig(configDao, "OVERDUE_FEE_PER_HOUR", BigDecimal.ZERO);
        int graceMinutes = readIntConfig(configDao, "GRACE_PERIOD_MINUTES", 15);
        int roundingMinutes = rule != null && rule.getRoundingMinutes() != null && rule.getRoundingMinutes().intValue() > 0
                ? rule.getRoundingMinutes().intValue()
                : Math.max(1, readIntConfig(configDao, "BILLING_ROUNDING_MINUTES", 60));

        BigDecimal overdueFee = BigDecimal.ZERO;
        if (targetTime != null && overduePerHour.compareTo(BigDecimal.ZERO) > 0) {
            LocalDateTime target = toLocal(targetTime).plusMinutes(graceMinutes);
            if (exit.isAfter(target)) {
                int overdueHours = (int) Math.ceil(Duration.between(target, exit).toMinutes() / 60.0);
                overdueFee = overduePerHour.multiply(BigDecimal.valueOf(Math.max(0, overdueHours)));
            }
        }

        FeeCalculator.Snapshot snapshot = new FeeCalculator.Snapshot(
                rule != null ? rule.getRuleId() : null,
                rule != null ? rule.getRevisionNo() : 1,
                firstHour, nextHour, dailyCap, roundingMinutes);
        FeeBreakdown result = calculateFeeFromSnapshot(snapshot, entryTime, exitTime, overdueFee, minFee);
        result.ruleDayType = "All";
        result.billedNights = (int) java.time.temporal.ChronoUnit.DAYS.between(entry.toLocalDate(), exit.toLocalDate());
        return result;
    }

    public FeeBreakdown calculateFeeFromSnapshot(FeeCalculator.Snapshot snapshot, Date entryTime,
            Date exitTime, BigDecimal overdueFee, BigDecimal minimumFee) {
        long minutes = Math.max(1L, Duration.between(
                toLocal(entryTime != null ? entryTime : new Date()),
                toLocal(exitTime != null ? exitTime : new Date())).toMinutes());
        FeeCalculator.Result calculated = FeeCalculator.calculate(snapshot, minutes, BigDecimal.ZERO,
                overdueFee, BigDecimal.ZERO, minimumFee);
        FeeBreakdown result = new FeeBreakdown();
        result.pricingRuleId = snapshot.ruleId;
        result.rateRevision = snapshot.revision;
        result.snapshotFirstHourPrice = snapshot.firstHourPrice;
        result.snapshotNextHourPrice = snapshot.nextHourPrice;
        result.snapshotMaxDailyPrice = snapshot.maxDailyPrice;
        result.snapshotRoundingMinutes = snapshot.roundingMinutes;
        result.baseFee = calculated.baseFee;
        result.extraHoursFee = calculated.extraHoursFee;
        result.baseAmount = calculated.parkingAmount;
        result.peakSurcharge = calculated.peakSurcharge;
        result.overdueFee = calculated.overdueFee;
        result.discount = calculated.discount;
        result.minimumFee = calculated.minimumFeeAdjustment;
        result.finalAmount = calculated.finalAmount;
        result.billedHours = calculated.billedHours;
        result.billedDays = calculated.billedDays;
        return result;
    }

    public FeeBreakdown calculateFeeFromSnapshotWithRateMetadata(FeeCalculator.Snapshot snapshot,
            Date entryTime, Date exitTime, BigDecimal overdueFee,
            BigDecimal rateDiscount, BigDecimal ratePeakSurcharge) {
        FeeBreakdown result = calculateFeeFromSnapshot(snapshot, entryTime, exitTime, overdueFee, BigDecimal.ZERO);
        result.discount = nonNegative(rateDiscount);
        result.peakSurcharge = nonNegative(ratePeakSurcharge);
        result.extraHoursFee = result.baseAmount.add(result.discount)
                .subtract(result.baseFee).subtract(result.peakSurcharge).max(BigDecimal.ZERO);
        return result;
    }

    private Pricingrules findApplicableRule(int vehicleTypeId, LocalDateTime when) {
        return withEm(em -> {
            List<Pricingrules> rows = em.createQuery(SQLCommands.PRICING_RULE_APPLICABLE, Pricingrules.class)
                    .setParameter("vehicleTypeId", vehicleTypeId)
                    .setParameter("effectiveDate", Date.from(when.toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant()))
                    .getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        });
    }

    private static LocalDateTime toLocal(Date date) {
        return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }

    private static BigDecimal readMoneyConfig(SystemConfigJpaController configDao, String key, BigDecimal fallback) {
        try {
            String value = configDao.getValue(key);
            if (value == null || value.trim().isEmpty()) {
                return fallback;
            }
            BigDecimal amount = new BigDecimal(value.trim());
            return amount.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : amount;
        } catch (Exception exception) {
            return fallback;
        }
    }

    private static int readIntConfig(SystemConfigJpaController configDao, String key, int fallback) {
        try {
            String value = configDao.getValue(key);
            return value == null || value.trim().isEmpty() ? fallback : Integer.parseInt(value.trim());
        } catch (Exception exception) {
            return fallback;
        }
    }

    private static BigDecimal nonNegative(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : value;
    }

    private static boolean sameMoney(BigDecimal left, BigDecimal right) {
        return nonNegative(left).compareTo(nonNegative(right)) == 0;
    }

    private BigDecimal fallbackPrice(int vehicleTypeId) {
        try {
            Pricingrules rule = queryFirst(
                    "SELECT p FROM Pricingrules p WHERE p.vehicleTypeId.vehicleTypeId = ?1 ORDER BY p.ruleId DESC",
                    Pricingrules.class, vehicleTypeId);
            if (rule != null && rule.getFirstHourPrice() != null) {
                return rule.getFirstHourPrice();
            }
        } catch (Exception ignored) {
        }
        return BigDecimal.ZERO;
    }

    public static final class FeeBreakdown {
        public BigDecimal baseAmount = BigDecimal.ZERO;
        public BigDecimal baseFee = BigDecimal.ZERO;
        public BigDecimal extraHoursFee = BigDecimal.ZERO;
        public BigDecimal minimumFee = BigDecimal.ZERO;
        public BigDecimal peakSurcharge = BigDecimal.ZERO;
        public BigDecimal overdueFee = BigDecimal.ZERO;
        public BigDecimal discount = BigDecimal.ZERO;
        public BigDecimal finalAmount = BigDecimal.ZERO;
        public Integer pricingRuleId;
        public int rateRevision = 1;
        public BigDecimal snapshotFirstHourPrice = BigDecimal.ZERO;
        public BigDecimal snapshotNextHourPrice = BigDecimal.ZERO;
        public BigDecimal snapshotMaxDailyPrice = BigDecimal.ZERO;
        public int snapshotRoundingMinutes = 60;
        public int billedHours;
        public int billedDays;
        public int billedNights;
        public String ruleDayType;
    }

    public static final class RevisionResult {
        public final int ruleId;
        public final int previousRuleId;
        public final int revision;
        public final boolean revised;

        public RevisionResult(int ruleId, int previousRuleId, int revision, boolean revised) {
            this.ruleId = ruleId;
            this.previousRuleId = previousRuleId;
            this.revision = revision;
            this.revised = revised;
        }
    }
}
