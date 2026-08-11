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
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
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
    public boolean updateRuleAndVehicleInfo(Integer ruleId, Integer vehicleTypeId, String dayType,
            BigDecimal firstHourPrice, BigDecimal nextHourPrice, BigDecimal maxDailyPrice,
            boolean active, String description) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Pricingrules rule = em.find(Pricingrules.class, ruleId);
            Vehicletype type = em.find(Vehicletype.class, vehicleTypeId);
            if (rule == null || type == null) {
                em.getTransaction().rollback();
                return false;
            }
            rule.setVehicleTypeId(type);
            rule.setDayType(normalizeDayType(dayType));
            rule.setFirstHourPrice(nonNegative(firstHourPrice));
            rule.setNextHourPrice(nonNegative(nextHourPrice));
            rule.setMaxDailyPrice(nonNegative(maxDailyPrice));
            rule.setIsActive(active);
            type.setPricePerHour(nonNegative(firstHourPrice));
            type.setPricePerDay(nonNegative(maxDailyPrice));
            type.setDescription(description);
            em.getTransaction().commit();
            return true;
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

        Duration stay = Duration.between(entry, exit);
        int billedHours = (int) Math.max(1, Math.ceil(stay.toMinutes() / 60.0));
        FeeBreakdown result = new FeeBreakdown();
        result.billedHours = billedHours;

        Pricingrules rule = findApplicableRule(vehicleTypeId, entry);
        BigDecimal firstHour = rule != null && rule.getFirstHourPrice() != null
                ? rule.getFirstHourPrice() : fallbackPrice(vehicleTypeId);
        BigDecimal nextHour = rule != null && rule.getNextHourPrice() != null
                ? rule.getNextHourPrice() : firstHour;
        BigDecimal dailyCap = rule != null && rule.getMaxDailyPrice() != null
                ? rule.getMaxDailyPrice() : firstHour.add(nextHour.multiply(BigDecimal.valueOf(23L)));

        int fullDays = billedHours / 24;
        int remainHours = billedHours % 24;
        BigDecimal dailyAmount = dailyCap.multiply(BigDecimal.valueOf(fullDays));
        BigDecimal base = dailyAmount.add(chargeWithinDay(remainHours, firstHour, nextHour, dailyCap));

        BigDecimal minFee = readMoneyConfig(configDao, "MIN_PARKING_FEE", BigDecimal.ZERO);
        BigDecimal overduePerHour = readMoneyConfig(configDao, "OVERDUE_FEE_PER_HOUR", BigDecimal.ZERO);
        int graceMinutes = readIntConfig(configDao, "GRACE_PERIOD_MINUTES", 15);
        BigDecimal overnightCap = readMoneyConfig(configDao, "MAX_OVERNIGHT_CHARGE", dailyCap);

        BigDecimal overdueFee = BigDecimal.ZERO;
        if (targetTime != null && overduePerHour.compareTo(BigDecimal.ZERO) > 0) {
            LocalDateTime target = toLocal(targetTime).plusMinutes(graceMinutes);
            if (exit.isAfter(target)) {
                int overdueHours = (int) Math.ceil(Duration.between(target, exit).toMinutes() / 60.0);
                overdueFee = overduePerHour.multiply(BigDecimal.valueOf(Math.max(0, overdueHours)));
            }
        }

        long overnightCount = java.time.temporal.ChronoUnit.DAYS.between(entry.toLocalDate(), exit.toLocalDate());
        result.billedNights = (int) overnightCount;

        BigDecimal parkingAmount = base;
        if (overnightCount > 0 && overnightCap.compareTo(BigDecimal.ZERO) > 0) {
            int completeNights = Math.max(0, billedHours / 24);
            int trailingHours = Math.max(0, billedHours % 24);
            parkingAmount = overnightCap.multiply(BigDecimal.valueOf(completeNights))
                    .add(chargeWithinDay(trailingHours, firstHour, nextHour, dailyCap));
        }

        BigDecimal finalAmount = parkingAmount.add(overdueFee);
        if (minFee.compareTo(BigDecimal.ZERO) > 0 && finalAmount.compareTo(minFee) < 0) {
            result.minimumFee = minFee.subtract(finalAmount);
            finalAmount = minFee;
        }

        result.baseAmount = base;
        result.dailyAmount = dailyAmount;
        result.overdueFee = overdueFee;
        result.finalAmount = finalAmount.setScale(0, RoundingMode.HALF_UP);
        result.billedDays = fullDays;
        result.ruleDayType = rule != null ? rule.getDayType() : "All";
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
                    .setMaxResults(1)
                    .getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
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
        public BigDecimal dailyAmount = BigDecimal.ZERO;
        public BigDecimal minimumFee = BigDecimal.ZERO;
        public BigDecimal overdueFee = BigDecimal.ZERO;
        public BigDecimal finalAmount = BigDecimal.ZERO;
        public int billedHours;
        public int billedDays;
        public int billedNights;
        public String ruleDayType;
    }
    
}
