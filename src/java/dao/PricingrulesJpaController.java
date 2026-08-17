/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Pricingrules;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;
import dto.Vehicletype;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import constants.SQLCommands;
import utils.FeeCalculator;

/**
 *
 * @author Walter Otter
 */
public class PricingrulesJpaController implements Serializable {

    public PricingrulesJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public void create(Pricingrules pricingrules) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Vehicletype vehicleTypeId = pricingrules.getVehicleTypeId();
            if (vehicleTypeId != null) {
                vehicleTypeId = em.getReference(vehicleTypeId.getClass(), vehicleTypeId.getVehicleTypeId());
                pricingrules.setVehicleTypeId(vehicleTypeId);
            }
            em.persist(pricingrules);
            if (vehicleTypeId != null) {
                if (vehicleTypeId.getPricingrulesList() == null) {
                    vehicleTypeId.setPricingrulesList(new java.util.ArrayList<>());
                }
                vehicleTypeId.getPricingrulesList().add(pricingrules);
                vehicleTypeId = em.merge(vehicleTypeId);
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findPricingrules(pricingrules.getRuleId()) != null) {
                throw new PreexistingEntityException("Pricingrules " + pricingrules + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void edit(Pricingrules pricingrules) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Pricingrules persistentPricingrules = em.find(Pricingrules.class, pricingrules.getRuleId());
            Vehicletype vehicleTypeIdOld = persistentPricingrules.getVehicleTypeId();
            Vehicletype vehicleTypeIdNew = pricingrules.getVehicleTypeId();
            if (vehicleTypeIdNew != null) {
                vehicleTypeIdNew = em.getReference(vehicleTypeIdNew.getClass(), vehicleTypeIdNew.getVehicleTypeId());
                pricingrules.setVehicleTypeId(vehicleTypeIdNew);
            }
            pricingrules = em.merge(pricingrules);
            if (vehicleTypeIdOld != null && !vehicleTypeIdOld.equals(vehicleTypeIdNew)) {
                vehicleTypeIdOld.getPricingrulesList().remove(pricingrules);
                vehicleTypeIdOld = em.merge(vehicleTypeIdOld);
            }
            if (vehicleTypeIdNew != null && !vehicleTypeIdNew.equals(vehicleTypeIdOld)) {
                vehicleTypeIdNew.getPricingrulesList().add(pricingrules);
                vehicleTypeIdNew = em.merge(vehicleTypeIdNew);
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = pricingrules.getRuleId();
                if (findPricingrules(id) == null) {
                    throw new NonexistentEntityException("The pricingrules with id " + id + " no longer exists.");
                }
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Pricingrules pricingrules;
            try {
                pricingrules = em.getReference(Pricingrules.class, id);
                pricingrules.getRuleId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The pricingrules with id " + id + " no longer exists.", enfe);
            }
            Vehicletype vehicleTypeId = pricingrules.getVehicleTypeId();
            if (vehicleTypeId != null) {
                vehicleTypeId.getPricingrulesList().remove(pricingrules);
                vehicleTypeId = em.merge(vehicleTypeId);
            }
            em.remove(pricingrules);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<Pricingrules> findPricingrulesEntities() {
        return findPricingrulesEntities(true, -1, -1);
    }

    public List<Pricingrules> findPricingrulesEntities(int maxResults, int firstResult) {
        return findPricingrulesEntities(false, maxResults, firstResult);
    }

    private List<Pricingrules> findPricingrulesEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Pricingrules.class));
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

    public Pricingrules findPricingrules(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Pricingrules.class, id);
        } finally {
            em.close();
        }
    }

    public int getPricingrulesCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Pricingrules> rt = cq.from(Pricingrules.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Lists pricing rules with vehicle-type details initialized.
     *
     * @return pricing rules ordered by vehicle type
     */
    public List<Pricingrules> listForAdmin() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(SQLCommands.PRICING_RULE_LIST, Pricingrules.class).getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Lists only active pricing rules with vehicle-type details initialized.
     * Used by the public pricing endpoint for the homepage.
     *
     * @return active pricing rules ordered by vehicle type
     */
    public List<Pricingrules> listActive() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(SQLCommands.PRICING_RULE_LIST_ACTIVE, Pricingrules.class).getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Updates a pricing rule and the denormalized vehicle-type display prices in
     * a single transaction.
     *
     * @param ruleId the existing rule identifier
     * @param vehicleTypeId the vehicle type identifier
     * @param dayType the normalized day type
     * @param firstHourPrice first-hour price
     * @param nextHourPrice next-hour price
     * @param maxDailyPrice maximum daily price
     * @param active whether the rule is active
     * @param description vehicle type description
     * @return true when both rows were found and updated
     */
    public RevisionResult reviseRuleAndVehicleInfo(Integer ruleId, Integer vehicleTypeId, String dayType,
            BigDecimal firstHourPrice, BigDecimal nextHourPrice, BigDecimal maxDailyPrice,
            boolean active, String description) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Pricingrules rule = em.find(Pricingrules.class, ruleId);
            Vehicletype type = em.find(Vehicletype.class, vehicleTypeId);
            if (rule == null || type == null) {
                em.getTransaction().rollback();
                return null;
            }
            String normalizedDay = normalizeDayType(dayType);
            BigDecimal first = nonNegative(firstHourPrice);
            BigDecimal next = nonNegative(nextHourPrice);
            BigDecimal cap = nonNegative(maxDailyPrice);
            boolean economicChange = !type.equals(rule.getVehicleTypeId())
                    || !normalizedDay.equals(rule.getDayType())
                    || !sameMoney(first, rule.getFirstHourPrice())
                    || !sameMoney(next, rule.getNextHourPrice())
                    || !sameMoney(cap, rule.getMaxDailyPrice());

            Pricingrules savedRule = rule;
            boolean revised = false;
            if (economicChange) {
                // Never mutate a tariff that may already be referenced by a historical payment.
                rule.setIsActive(false);
                Pricingrules revision = new Pricingrules();
                revision.setVehicleTypeId(type);
                revision.setStartTime(rule.getStartTime());
                revision.setEndTime(rule.getEndTime());
                revision.setDayType(normalizedDay);
                revision.setFirstHourPrice(first);
                revision.setNextHourPrice(next);
                revision.setMaxDailyPrice(cap);
                revision.setIsActive(active);
                Date today = java.sql.Date.valueOf(java.time.LocalDate.now());
                revision.setEffectiveFrom(today);
                revision.setEffectiveTo(rule.getEffectiveTo() != null && !rule.getEffectiveTo().before(today)
                        ? rule.getEffectiveTo() : java.sql.Date.valueOf("9999-12-31"));
                revision.setRevisionNo(Math.max(1, rule.getRevisionNo()) + 1);
                revision.setReplacesRuleId(rule.getRuleId());
                revision.setCreatedAt(new Date());
                em.persist(revision);
                em.flush();
                em.createNativeQuery("UPDATE dbo.Parking_slot SET rate_plan_id = ? WHERE rate_plan_id = ?")
                        .setParameter(1, revision.getRuleId()).setParameter(2, rule.getRuleId()).executeUpdate();
                savedRule = revision;
                revised = true;
            } else {
                rule.setIsActive(active);
            }
            type.setPricePerHour(nonNegative(firstHourPrice));
            type.setPricePerDay(nonNegative(maxDailyPrice));
            type.setDescription(description);
            em.getTransaction().commit();
            return new RevisionResult(savedRule.getRuleId(), ruleId, savedRule.getRevisionNo(), revised);
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Calculates a fee quote for a vehicle type and time window.
     *
     * @param vehicleTypeId vehicle type identifier
     * @param entryTime parking start time
     * @param exitTime parking end time
     * @param targetTime optional target time for overdue calculation
     * @param configDao system configuration DAO for fee caps
     * @return the calculated fee breakdown
     */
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
        int roundingMinutes = Math.max(1, readIntConfig(configDao, "BILLING_ROUNDING_MINUTES", 60));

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
        FeeBreakdown result = calculateFeeFromSnapshot(snapshot, entryTime, exitTime, overdueFee,
                BigDecimal.ZERO, minFee);
        result.ruleDayType = rule != null ? rule.getDayType() : "All";
        result.billedNights = (int) java.time.temporal.ChronoUnit.DAYS.between(
                entry.toLocalDate(), exit.toLocalDate());

        // A narrower time-window rule is a peak/off-peak rule. Preserve the
        // difference from the all-day baseline as surcharge/discount detail.
        Pricingrules baseline = findBaselineRule(vehicleTypeId, entry);
        if (rule != null && baseline != null && !rule.getRuleId().equals(baseline.getRuleId())) {
            FeeCalculator.Snapshot baselineSnapshot = new FeeCalculator.Snapshot(
                    baseline.getRuleId(), baseline.getRevisionNo(), baseline.getFirstHourPrice(),
                    baseline.getNextHourPrice(), baseline.getMaxDailyPrice(), roundingMinutes);
            FeeBreakdown baselineFee = calculateFeeFromSnapshot(baselineSnapshot, entryTime, exitTime,
                    BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
            BigDecimal difference = result.baseAmount.subtract(baselineFee.baseAmount);
            if (difference.signum() > 0) {
                result.peakSurcharge = difference;
                result.baseFee = baselineFee.baseFee;
                result.extraHoursFee = baselineFee.extraHoursFee;
            } else if (difference.signum() < 0) {
                result.discount = difference.abs();
                result.baseFee = baselineFee.baseFee;
                result.extraHoursFee = baselineFee.extraHoursFee;
            }
        }
        return result;
    }

    /** Calculates a later checkout exclusively from the booking-time snapshot. */
    public FeeBreakdown calculateFeeFromSnapshot(FeeCalculator.Snapshot snapshot, Date entryTime,
            Date exitTime, BigDecimal overdueFee, BigDecimal discount, BigDecimal minimumFee) {
        long minutes = Math.max(1L, Duration.between(
                toLocal(entryTime != null ? entryTime : new Date()),
                toLocal(exitTime != null ? exitTime : new Date())).toMinutes());
        FeeCalculator.Result calculated = FeeCalculator.calculate(snapshot, minutes, BigDecimal.ZERO,
                overdueFee, discount, minimumFee);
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
        result.dailyAmount = calculated.dailyAmount;
        result.peakSurcharge = calculated.peakSurcharge;
        result.overdueFee = calculated.overdueFee;
        result.discount = calculated.discount;
        result.minimumFee = calculated.minimumFeeAdjustment;
        result.finalAmount = calculated.finalAmount;
        result.billedHours = calculated.billedHours;
        result.billedDays = calculated.billedDays;
        return result;
    }

    /**
     * Reprices a duration from an immutable tariff snapshot while retaining the
     * original peak/off-peak labels as breakdown metadata. The selected tariff
     * already encodes that difference, so the metadata is deliberately not
     * charged or discounted a second time.
     */
    public FeeBreakdown calculateFeeFromSnapshotWithRateMetadata(FeeCalculator.Snapshot snapshot,
            Date entryTime, Date exitTime, BigDecimal overdueFee,
            BigDecimal rateDiscount, BigDecimal ratePeakSurcharge) {
        FeeBreakdown result = calculateFeeFromSnapshot(snapshot, entryTime, exitTime,
                overdueFee, BigDecimal.ZERO, BigDecimal.ZERO);
        result.discount = nonNegative(rateDiscount);
        result.peakSurcharge = nonNegative(ratePeakSurcharge);
        result.extraHoursFee = result.baseAmount.add(result.discount)
                .subtract(result.baseFee).subtract(result.peakSurcharge).max(BigDecimal.ZERO);
        return result;
    }

    /**
     * Finds the best active pricing rule for a time.
     *
     * @param vehicleTypeId vehicle type identifier
     * @param when target time
     * @return matching rule, or null
     */
    private Pricingrules findApplicableRule(int vehicleTypeId, LocalDateTime when) {
        EntityManager em = getEntityManager();
        try {
            DayOfWeek day = when.getDayOfWeek();
            String dayType = (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY) ? "Weekend" : "Weekday";
            List<Pricingrules> rows = em.createQuery(SQLCommands.PRICING_RULE_APPLICABLE, Pricingrules.class)
                    .setParameter("vehicleTypeId", vehicleTypeId)
                    .setParameter("effectiveDate", Date.from(when.toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant()))
                    .setParameter("dayType", dayType)
                    .getResultList();
            Pricingrules best = null;
            long bestWindow = Long.MAX_VALUE;
            for (Pricingrules row : rows) {
                if (matchesTimeWindow(row, when.toLocalTime())) {
                    long window = windowMinutes(row);
                    if (best == null || window < bestWindow) {
                        best = row;
                        bestWindow = window;
                    }
                }
            }
            return best;
        } finally {
            em.close();
        }
    }

    private Pricingrules findBaselineRule(int vehicleTypeId, LocalDateTime when) {
        EntityManager em = getEntityManager();
        try {
            DayOfWeek day = when.getDayOfWeek();
            String dayType = day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY ? "Weekend" : "Weekday";
            List<Pricingrules> rows = em.createQuery(SQLCommands.PRICING_RULE_APPLICABLE, Pricingrules.class)
                    .setParameter("vehicleTypeId", vehicleTypeId)
                    .setParameter("effectiveDate", Date.from(when.toLocalDate().atStartOfDay(ZoneId.systemDefault()).toInstant()))
                    .setParameter("dayType", dayType).getResultList();
            Pricingrules best = null;
            long widest = -1L;
            for (Pricingrules row : rows) {
                long window = windowMinutes(row);
                if (matchesTimeWindow(row, when.toLocalTime()) && window > widest) {
                    best = row;
                    widest = window;
                }
            }
            return best;
        } finally {
            em.close();
        }
    }

    private boolean matchesTimeWindow(Pricingrules rule, LocalTime when) {
        if (rule.getStartTime() == null || rule.getEndTime() == null) return true;
        LocalTime start = toLocal(rule.getStartTime()).toLocalTime();
        LocalTime end = toLocal(rule.getEndTime()).toLocalTime();
        if (start.equals(end)) return true;
        return start.isBefore(end) ? !when.isBefore(start) && when.isBefore(end)
                : !when.isBefore(start) || when.isBefore(end);
    }

    private long windowMinutes(Pricingrules rule) {
        if (rule.getStartTime() == null || rule.getEndTime() == null) return 1440L;
        LocalTime start = toLocal(rule.getStartTime()).toLocalTime();
        LocalTime end = toLocal(rule.getEndTime()).toLocalTime();
        long minutes = Duration.between(start, end).toMinutes();
        return minutes <= 0 ? minutes + 1440L : minutes;
    }

    /**
     * Converts a date to local date time.
     *
     * @param date the date to convert
     * @return local date time
     */
    private LocalDateTime toLocal(Date date) {
        return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }

    /**
     * Calculates a single day's charge.
     *
     * @param hours billed hours inside the day
     * @param firstHour first hour price
     * @param nextHour subsequent hour price
     * @param dailyCap maximum charge for the day
     * @return capped charge
     */
    private BigDecimal chargeWithinDay(int hours, BigDecimal firstHour, BigDecimal nextHour, BigDecimal dailyCap) {
        if (hours <= 0) {
            return BigDecimal.ZERO;
        }
        if (hours == 1) {
            return firstHour;
        }
        return firstHour.add(nextHour.multiply(BigDecimal.valueOf(hours - 1L))).min(dailyCap);
    }

    /**
     * Reads a non-negative money configuration.
     *
     * @param configDao configuration DAO
     * @param key config key
     * @param fallback fallback value
     * @return parsed money value
     */
    private BigDecimal readMoneyConfig(SystemConfigJpaController configDao, String key, BigDecimal fallback) {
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

    /**
     * Reads an integer configuration.
     *
     * @param configDao configuration DAO
     * @param key config key
     * @param fallback fallback value
     * @return parsed integer value
     */
    private int readIntConfig(SystemConfigJpaController configDao, String key, int fallback) {
        try {
            String value = configDao.getValue(key);
            return value == null || value.trim().isEmpty() ? fallback : Integer.parseInt(value.trim());
        } catch (Exception exception) {
            return fallback;
        }
    }

    /**
     * Normalizes a day type.
     *
     * @param dayType raw day type
     * @return supported day type
     */
    private String normalizeDayType(String dayType) {
        if ("Weekday".equalsIgnoreCase(dayType)) {
            return "Weekday";
        }
        if ("Weekend".equalsIgnoreCase(dayType)) {
            return "Weekend";
        }
        return "All";
    }

    /**
     * Ensures money is non-negative.
     *
     * @param value money value
     * @return non-negative value
     */
    private BigDecimal nonNegative(BigDecimal value) {
        return value == null || value.compareTo(BigDecimal.ZERO) < 0 ? BigDecimal.ZERO : value;
    }

    private boolean sameMoney(BigDecimal left, BigDecimal right) {
        return nonNegative(left).compareTo(nonNegative(right)) == 0;
    }

    /**
     * Returns a legacy fallback price when no pricing rule is configured.
     *
     * @param vehicleTypeId vehicle type identifier
     * @return fallback amount
     */
    private BigDecimal fallbackPrice(int vehicleTypeId) {
        switch (vehicleTypeId) {
            case 1:
                return new BigDecimal("4000");
            case 2:
                return new BigDecimal("6000");
            case 3:
                return new BigDecimal("7000");
            default:
                return new BigDecimal("10000");
        }
    }

    /** Fee quote returned to finance/payment controllers. */
    public static final class FeeBreakdown {
        public BigDecimal baseAmount = BigDecimal.ZERO;
        public BigDecimal baseFee = BigDecimal.ZERO;
        public BigDecimal extraHoursFee = BigDecimal.ZERO;
        public BigDecimal dailyAmount = BigDecimal.ZERO;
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
