/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.IllegalOrphanException;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import java.io.Serializable;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;
import dto.Parkingarea;
import dto.Booking;
import dto.Parkingslot;
import dto.Refundexception;
import dto.Staff;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import constants.SQLCommands;
import utils.JpaFactory;

/**
 *
 * @author Walter Otter
 */
public class ParkingslotJpaController implements Serializable {

    public ParkingslotJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public void create(Parkingslot parkingslot) throws PreexistingEntityException, Exception {
        if (parkingslot.getBookingList() == null) {
            parkingslot.setBookingList(new ArrayList<Booking>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Parkingarea areaId = parkingslot.getAreaId();
            if (areaId != null) {
                areaId = em.getReference(areaId.getClass(), areaId.getAreaId());
                parkingslot.setAreaId(areaId);
            }
            List<Booking> attachedBookingList = new ArrayList<Booking>();
            for (Booking bookingListBookingToAttach : parkingslot.getBookingList()) {
                bookingListBookingToAttach = em.getReference(bookingListBookingToAttach.getClass(), bookingListBookingToAttach.getBookingId());
                attachedBookingList.add(bookingListBookingToAttach);
            }
            parkingslot.setBookingList(attachedBookingList);
            em.persist(parkingslot);
            if (areaId != null) {
                areaId.getParkingslotList().add(parkingslot);
                areaId = em.merge(areaId);
            }
            for (Booking bookingListBooking : parkingslot.getBookingList()) {
                Parkingslot oldSlotIdOfBookingListBooking = bookingListBooking.getSlotId();
                bookingListBooking.setSlotId(parkingslot);
                bookingListBooking = em.merge(bookingListBooking);
                if (oldSlotIdOfBookingListBooking != null) {
                    oldSlotIdOfBookingListBooking.getBookingList().remove(bookingListBooking);
                    oldSlotIdOfBookingListBooking = em.merge(oldSlotIdOfBookingListBooking);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findParkingslot(parkingslot.getSlotId()) != null) {
                throw new PreexistingEntityException("Parkingslot " + parkingslot + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void edit(Parkingslot parkingslot) throws IllegalOrphanException, NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Parkingslot persistentParkingslot = em.find(Parkingslot.class, parkingslot.getSlotId());
            Parkingarea areaIdOld = persistentParkingslot.getAreaId();
            Parkingarea areaIdNew = parkingslot.getAreaId();
            List<Booking> bookingListOld = persistentParkingslot.getBookingList();
            List<Booking> bookingListNew = parkingslot.getBookingList();
            List<String> illegalOrphanMessages = null;
            for (Booking bookingListOldBooking : bookingListOld) {
                if (!bookingListNew.contains(bookingListOldBooking)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Booking " + bookingListOldBooking + " since its slotId field is not nullable.");
                }
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            if (areaIdNew != null) {
                areaIdNew = em.getReference(areaIdNew.getClass(), areaIdNew.getAreaId());
                parkingslot.setAreaId(areaIdNew);
            }
            List<Booking> attachedBookingListNew = new ArrayList<Booking>();
            for (Booking bookingListNewBookingToAttach : bookingListNew) {
                bookingListNewBookingToAttach = em.getReference(bookingListNewBookingToAttach.getClass(), bookingListNewBookingToAttach.getBookingId());
                attachedBookingListNew.add(bookingListNewBookingToAttach);
            }
            bookingListNew = attachedBookingListNew;
            parkingslot.setBookingList(bookingListNew);
            parkingslot = em.merge(parkingslot);
            if (areaIdOld != null && !areaIdOld.equals(areaIdNew)) {
                areaIdOld.getParkingslotList().remove(parkingslot);
                areaIdOld = em.merge(areaIdOld);
            }
            if (areaIdNew != null && !areaIdNew.equals(areaIdOld)) {
                areaIdNew.getParkingslotList().add(parkingslot);
                areaIdNew = em.merge(areaIdNew);
            }
            for (Booking bookingListNewBooking : bookingListNew) {
                if (!bookingListOld.contains(bookingListNewBooking)) {
                    Parkingslot oldSlotIdOfBookingListNewBooking = bookingListNewBooking.getSlotId();
                    bookingListNewBooking.setSlotId(parkingslot);
                    bookingListNewBooking = em.merge(bookingListNewBooking);
                    if (oldSlotIdOfBookingListNewBooking != null && !oldSlotIdOfBookingListNewBooking.equals(parkingslot)) {
                        oldSlotIdOfBookingListNewBooking.getBookingList().remove(bookingListNewBooking);
                        oldSlotIdOfBookingListNewBooking = em.merge(oldSlotIdOfBookingListNewBooking);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = parkingslot.getSlotId();
                if (findParkingslot(id) == null) {
                    throw new NonexistentEntityException("The parkingslot with id " + id + " no longer exists.");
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
     * Updates a parking slot record directly using atomic native SQL.
     * This avoids EclipseLink JPA detached-collection orphan verification failures
     * when modifying slot status or properties with existing booking histories.
     *
     * @param parkingslot the slot containing updated values
     * @throws Exception if a database error occurs
     */
    public void editNative(Parkingslot parkingslot) throws Exception {
        if (parkingslot == null || parkingslot.getSlotId() == null) {
            throw new IllegalArgumentException("Parking slot or slot ID cannot be null for editNative");
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            em.createNativeQuery(
                "UPDATE dbo.Parking_slot SET slot_code = ?, slot_type = ?, status = ?, is_active = ?, "
                + "area_id = ?, vehicle_type_id = ?, rate_plan_id = ? WHERE slot_id = ?")
                .setParameter(1, parkingslot.getSlotCode())
                .setParameter(2, parkingslot.getSlotType())
                .setParameter(3, parkingslot.getStatus())
                .setParameter(4, Boolean.TRUE.equals(parkingslot.getIsActive()) ? 1 : 0)
                .setParameter(5, parkingslot.getAreaId() != null ? parkingslot.getAreaId().getAreaId() : null)
                .setParameter(6, parkingslot.getVehicleTypeId() != null ? parkingslot.getVehicleTypeId().getVehicleTypeId() : null)
                .setParameter(7, parkingslot.getRatePlanId() != null ? parkingslot.getRatePlanId().getRuleId() : null)
                .setParameter(8, parkingslot.getSlotId())
                .executeUpdate();
            em.getTransaction().commit();
            if (emf != null && emf.getCache() != null) {
                emf.getCache().evict(Parkingslot.class);
            }
        } catch (Exception ex) {
            if (em != null && em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Retrieves upcoming future reservations starting within the next specified hours window.
     * Used by Facility Management to display the dynamic Future Reservation Horizon on available slots.
     *
     * @param hoursAhead the look-ahead horizon window in hours (e.g., 24 or 48)
     * @return a Map keyed by slotId containing the next scheduled booking details
     */
    public java.util.Map<Integer, java.util.Map<String, Object>> findUpcomingBookingsRadar(int hoursAhead) {
        java.util.Map<Integer, java.util.Map<String, Object>> radarMap = new java.util.HashMap<Integer, java.util.Map<String, Object>>();
        EntityManager em = getEntityManager();
        try {
            String sql = "SELECT "
                    + "b.slot_id, "
                    + "b.booking_id, "
                    + "b.target_time, "
                    + "b.departure_time, "
                    + "COALESCE(b.customer_name, c.name, 'Guest Customer') AS customer_name, "
                    + "COALESCE(t.license_plate_snapshot, b.license_plate, v.license_plate, 'N/A') AS license_plate, "
                    + "COALESCE(vt.type_name, 'Standard') AS vehicle_type_name, "
                    + "DATEDIFF(minute, GETDATE(), b.target_time) AS minutes_until_start "
                    + "FROM dbo.Booking b "
                    + "LEFT JOIN dbo.Customer c ON c.customer_id = b.customer_id "
                    + "LEFT JOIN dbo.Vehicle v ON (v.license_plate = b.license_plate AND (b.customer_id IS NULL OR v.customer_id = b.customer_id)) "
                    + "LEFT JOIN dbo.Ticket t ON t.booking_id = b.booking_id "
                    + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = COALESCE(b.vehicle_type_id, v.vehicle_type_id) "
                    + "WHERE b.slot_id IS NOT NULL "
                    + "  AND UPPER(LTRIM(RTRIM(b.status))) NOT IN ('COMPLETED', 'CANCELED', 'CANCELLED', 'EXPIRED', 'REJECTED', 'OCCUPIED') "
                    + "  AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) >= DATEADD(minute, -120, GETDATE()) "
                    + "  AND b.target_time <= DATEADD(hour, ?, GETDATE()) "
                    + "  AND NOT EXISTS (SELECT 1 FROM dbo.Ticket tk WHERE tk.booking_id = b.booking_id AND tk.check_out_time IS NOT NULL) "
                    + "ORDER BY CASE WHEN b.target_time <= GETDATE() THEN 0 ELSE 1 END ASC, b.target_time ASC";

            List<Object[]> rows = em.createNativeQuery(sql)
                    .setParameter(1, hoursAhead)
                    .getResultList();

            for (Object[] r : rows) {
                if (r[0] == null) continue;
                Integer slotId = ((Number) r[0]).intValue();
                if (!radarMap.containsKey(slotId)) {
                    java.util.Map<String, Object> item = new java.util.LinkedHashMap<String, Object>();
                    item.put("bookingId", r[1]);
                    item.put("startTime", r[2] != null ? r[2].toString() : null);
                    item.put("endTime", r[3] != null ? r[3].toString() : null);
                    item.put("customerName", r[4] != null ? r[4].toString().trim() : "Guest Customer");
                    item.put("licensePlate", r[5] != null ? r[5].toString().trim() : "N/A");
                    item.put("vehicleTypeName", r[6] != null ? r[6].toString().trim() : "Standard");
                    item.put("minutesUntilStart", r[7]);
                    item.put("totalBookings", 1);
                    radarMap.put(slotId, item);
                } else {
                    java.util.Map<String, Object> item = radarMap.get(slotId);
                    int currentCount = item.get("totalBookings") instanceof Number ? ((Number) item.get("totalBookings")).intValue() : 1;
                    item.put("totalBookings", currentCount + 1);
                }
            }
            return radarMap;
        } catch (Exception ex) {
            return radarMap;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public java.util.Map<String, Object> findLiveSlotSession(Integer slotId) {
        if (slotId == null) return null;
        EntityManager em = getEntityManager();
        try {
            String liveSql = "SELECT TOP 1 "
                    + "b.booking_id, "
                    + "COALESCE(b.status, t.status, s.status) AS booking_status, "
                    + "COALESCE(t.entry_time, b.target_time, b.created_at) AS start_time, "
                    + "COALESCE(b.departure_time, t.check_out_time, t.expected_check_out_at) AS end_time, "
                    + "t.ticket_id, "
                    + "t.ticket_code, "
                    + "t.entry_time, "
                    + "t.status AS ticket_status, "
                    + "COALESCE(b.customer_id, v.customer_id) AS customer_id, "
                    + "COALESCE(b.customer_name, c.name, 'Guest Customer') AS customer_name, "
                    + "COALESCE(b.customer_email, c.email, '') AS customer_email, "
                    + "COALESCE(t.license_plate_snapshot, b.license_plate, v.license_plate, 'N/A') AS license_plate, "
                    + "COALESCE(vt.type_name, s.slot_type, 'Standard') AS vehicle_type_name, "
                    + "s.slot_code, "
                    + "s.status AS slot_status, "
                    + "COALESCE(b.source_type, t.ticket_type, 'STANDARD') AS source_type, "
                    + "COALESCE(b.payment_method, 'Cash') AS payment_method, "
                    + "CASE "
                    + "  WHEN (t.ticket_id IS NOT NULL AND t.check_out_time IS NULL AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED', 'EXPIRED')) THEN CAST(0 AS bit) "
                    + "  WHEN (b.booking_id IS NOT NULL AND UPPER(LTRIM(RTRIM(COALESCE(b.status, '')))) IN ('OCCUPIED', 'ACTIVE', 'CONFIRMED', 'PENDING') AND (b.departure_time IS NULL OR b.departure_time >= DATEADD(minute, -15, GETDATE()))) THEN CAST(0 AS bit) "
                    + "  ELSE CAST(1 AS bit) "
                    + "END AS is_historical, "
                    + "CASE WHEN mp.pass_id IS NOT NULL THEN CAST(1 AS bit) ELSE CAST(0 AS bit) END AS has_monthly_pass, "
                    + "mp.pass_code AS monthly_pass_code, "
                    + "mpp.plan_name AS monthly_pass_plan "
                    + "FROM dbo.Parking_slot s "
                    + "LEFT JOIN dbo.Booking b ON b.slot_id = s.slot_id "
                    + "LEFT JOIN dbo.Ticket t ON t.booking_id = b.booking_id "
                    + "LEFT JOIN dbo.Vehicle v ON (v.vehicle_id = t.vehicle_id OR (v.license_plate = COALESCE(t.license_plate_snapshot, b.license_plate) AND v.license_plate IS NOT NULL)) "
                    + "LEFT JOIN dbo.Customer c ON c.customer_id = COALESCE(b.customer_id, v.customer_id) "
                    + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = COALESCE(b.vehicle_type_id, s.vehicle_type_id) "
                    + "LEFT JOIN dbo.Monthly_pass mp ON mp.status = 'ACTIVE' "
                    + "  AND GETDATE() BETWEEN mp.start_date AND mp.end_date "
                    + "  AND (mp.license_plate = COALESCE(t.license_plate_snapshot, b.license_plate, v.license_plate) OR (COALESCE(b.customer_id, v.customer_id) IS NOT NULL AND mp.customer_id = COALESCE(b.customer_id, v.customer_id))) "
                    + "LEFT JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                    + "WHERE s.slot_id = ? "
                    + "ORDER BY is_historical ASC, "
                    + "  CASE WHEN (t.ticket_id IS NOT NULL AND t.check_out_time IS NULL AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED', 'EXPIRED')) THEN 0 ELSE 1 END ASC, "
                    + "  COALESCE(t.entry_time, b.target_time, b.created_at) DESC";

            List<Object[]> rows = em.createNativeQuery(liveSql).setParameter(1, slotId).getResultList();

            if (rows == null || rows.isEmpty()) return null;
            Object[] r = rows.get(0);
            if (r[0] == null && r[4] == null && (r[11] == null || "N/A".equals(r[11]))) {
                return null;
            }
            java.util.Map<String, Object> map = new java.util.LinkedHashMap<String, Object>();
            map.put("bookingId", r[0]);
            map.put("bookingStatus", r[1] != null ? r[1].toString().trim() : null);
            map.put("startTime", r[2] != null ? r[2].toString() : null);
            map.put("endTime", r[3] != null ? r[3].toString() : null);
            map.put("ticketId", r[4]);
            map.put("ticketCode", r[5] != null ? r[5].toString().trim() : null);
            map.put("entryTime", r[6] != null ? r[6].toString() : null);
            map.put("ticketStatus", r[7] != null ? r[7].toString().trim() : null);
            map.put("customerId", r[8]);
            map.put("customerName", r[9] != null ? r[9].toString().trim() : "Unknown");
            map.put("customerEmail", r[10] != null ? r[10].toString().trim() : "");
            map.put("licensePlate", r[11] != null ? r[11].toString().trim() : "N/A");
            map.put("vehicleTypeName", r[12] != null ? r[12].toString().trim() : "Standard");
            map.put("slotCode", r[13] != null ? r[13].toString().trim() : "");
            map.put("slotStatus", r[14] != null ? r[14].toString().trim() : "");
            map.put("sourceType", r.length > 15 && r[15] != null ? r[15].toString().trim() : "STANDARD");
            map.put("paymentMethod", r.length > 16 && r[16] != null ? r[16].toString().trim() : "Cash");
            map.put("isHistorical", r.length > 17 && r[17] != null && Boolean.parseBoolean(r[17].toString()));
            map.put("hasMonthlyPass", r.length > 18 && r[18] != null && Boolean.parseBoolean(r[18].toString()));
            map.put("monthlyPassCode", r.length > 19 && r[19] != null ? r[19].toString().trim() : null);
            map.put("monthlyPassPlan", r.length > 20 && r[20] != null ? r[20].toString().trim() : null);
            return map;
        } finally {
            em.close();
        }
    }

    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Parkingslot parkingslot;
            try {
                parkingslot = em.getReference(Parkingslot.class, id);
                parkingslot.getSlotId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The parkingslot with id " + id + " no longer exists.", enfe);
            }
            List<String> illegalOrphanMessages = null;
            List<Booking> bookingListOrphanCheck = parkingslot.getBookingList();
            for (Booking bookingListOrphanCheckBooking : bookingListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Parkingslot (" + parkingslot + ") cannot be destroyed since the Booking " + bookingListOrphanCheckBooking + " in its bookingList field has a non-nullable slotId field.");
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            Parkingarea areaId = parkingslot.getAreaId();
            if (areaId != null) {
                areaId.getParkingslotList().remove(parkingslot);
                areaId = em.merge(areaId);
            }
            em.remove(parkingslot);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<Parkingslot> findParkingslotEntities() {
        return findParkingslotEntities(true, -1, -1);
    }

    public List<Parkingslot> findParkingslotEntities(int maxResults, int firstResult) {
        return findParkingslotEntities(false, maxResults, firstResult);
    }

    private List<Parkingslot> findParkingslotEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Parkingslot.class));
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

    public Parkingslot findParkingslot(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Parkingslot.class, id);
        } finally {
            em.close();
        }
    }

    public int getParkingslotCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Parkingslot> rt = cq.from(Parkingslot.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    // ---------- Slot summary queries (used by SlotSummaryController) ----------

    /**
     * Returns overall parking-slot totals as {@code [total, occupied, reserved]}.
     *
     * <p>The caller computes {@code available = total - occupied - reserved}.
     * Uses {@link utils.SQLCommands#SLOT_SUMMARY_TOTALS}.</p>
     *
     * @return an {@code int[3]} where index 0 = total, 1 = occupied, 2 = reserved
     */
    public int[] getSlotSummaryTotals() {
        EntityManager em = getEntityManager();
        try {
            List<Object[]> rows = em.createNativeQuery(constants.SQLCommands.SLOT_SUMMARY_TOTALS)
                .getResultList();

            if (rows.isEmpty()) {
                return new int[] {0, 0, 0};
            }
            Object[] row = rows.get(0);
            return new int[] {
                ((Number) row[0]).intValue(),  // total
                ((Number) row[1]).intValue(),  // occupied
                ((Number) row[2]).intValue()   // reserved
            };
        } finally {
            em.close();
        }
    }

    /**
     * Returns 3-Tier Horizon reservation metrics:
     * index 0 = awaitingArrival (due now / within 30 min)
     * index 1 = scheduledToday (within next 24 hours)
     * index 2 = advancePipeline (total future active confirmed bookings)
     */
    public int[] getHorizonReservationCounts() {
        EntityManager em = getEntityManager();
        try {
            String sql = "SELECT "
                    + "COALESCE(SUM(CASE WHEN b.target_time <= DATEADD(minute, 30, GETDATE()) AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) >= DATEADD(minute, -15, GETDATE()) THEN 1 ELSE 0 END), 0) AS awaiting_arrival, "
                    + "COALESCE(SUM(CASE WHEN b.target_time > DATEADD(minute, 30, GETDATE()) AND b.target_time <= DATEADD(hour, 24, GETDATE()) THEN 1 ELSE 0 END), 0) AS scheduled_today, "
                    + "COALESCE(SUM(CASE WHEN b.target_time > DATEADD(hour, 24, GETDATE()) THEN 1 ELSE 0 END), 0) AS advance_pipeline "
                    + "FROM dbo.Booking b "
                    + "WHERE LOWER(LTRIM(RTRIM(b.status))) IN ('active', 'confirmed') "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = b.booking_id AND t.check_out_time IS NOT NULL)";
            List<Object[]> rows = em.createNativeQuery(sql).getResultList();
            if (rows.isEmpty()) {
                return new int[] {0, 0, 0};
            }
            Object[] row = rows.get(0);
            return new int[] {
                ((Number) row[0]).intValue(),
                ((Number) row[1]).intValue(),
                ((Number) row[2]).intValue()
            };
        } catch (Exception e) {
            return new int[] {0, 0, 0};
        } finally {
            em.close();
        }
    }

    /**
     * Returns a per-zone breakdown of parking slots.
     *
     * <p>Each row is {@code [areaCode (String), zoneTotal (int), zoneOccupied (int)]}.
     * Uses {@link utils.SQLCommands#SLOT_SUMMARY_ZONE_BREAKDOWN}.</p>
     *
     * @return a list of {@code Object[3]} rows
     */
    public List<Object[]> getSlotZoneBreakdown() {
        EntityManager em = getEntityManager();
        try {
            return em.createNativeQuery(constants.SQLCommands.SLOT_SUMMARY_ZONE_BREAKDOWN)
                .getResultList();
        } finally {
            em.close();
        }
    }
    /**
     * Returns every parking slot's code and current status.
     *
     * <p>Each row is {@code [slotCode (String), status (String)]}.
     * Uses {@link utils.SQLCommands#SLOT_STATUS_ALL}.</p>
     *
     * @return a list of {@code Object[2]} rows ordered by slot code
     */
    public List<Object[]> getSlotStatuses() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(constants.SQLCommands.SLOT_STATUS_ALL, Object[].class)
                .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Returns slots for the customer payment slot map.
     *
     * @param arrivalTime optional arrival time
     * @param departureTime optional departure time
     * @param ownHoldId optional hold id to ignore
     * @param ownHoldToken optional hold token to ignore
     * @return rows [slotId, slotCode, slotType, status, areaId, areaCode, mapLayout,
     * floorId, floorName, floorCode, buildingId, buildingCode, buildingName]
     */
    public List<String[]> getAllSlotsForMap(Date arrivalTime, Date departureTime,
            Integer ownHoldId, String ownHoldToken) {
        EntityManager em = getEntityManager();
        try {
            boolean hasWindow = arrivalTime != null && departureTime != null;
            // Read buffer from SystemConfig (default 5 minutes)
            int bufferMin = 5;
            try {
                String bufStr = JpaFactory.getSystemConfigController()
                        .getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
                if (bufStr != null && !bufStr.trim().isEmpty()) {
                    bufferMin = Math.max(0, Integer.parseInt(bufStr.trim()));
                }
            } catch (Exception e) { /* fallback to 5 */ }
            // Slot location columns: area id/code, layout, floor id/name/code,
            // building id/code/name.
            String locationCols = ", s.area_id, a.area_code, COALESCE(a.map_layout, 'STANDARD_CAR'), "
                    + "a.floor_id, COALESCE(f.name, f.floor_code, ''), f.floor_code, "
                    + "f.building_id, b.code, COALESCE(b.name, '') ";
            String locationJoins = " LEFT JOIN dbo.Floor f ON a.floor_id = f.floor_id "
                    + "LEFT JOIN dbo.Building b ON f.building_id = b.building_id ";
            // Hide deactivated/removed facility entities. Maintenance and out-of-
            // service slots stay visible so the UI can render them as disabled.
            String activeFilter = " WHERE COALESCE(s.is_active, 1) = 1 "
                    + "AND LOWER(LTRIM(RTRIM(COALESCE(s.status, '')))) <> 'removed' "
                    + "AND COALESCE(a.is_active, 1) = 1 "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(a.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(f.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(b.status, 'ACTIVE')))) = 'ACTIVE' ";
            // Active slot holds by other customers block the requested window
            // exactly like the hold endpoint (arrival/departure padded by the
            // turnaround buffer). The caller's own hold is excluded so their
            // currently selected slot stays visible as available.
            String ownHoldExclusion = (ownHoldId != null && ownHoldToken != null)
                    ? " AND NOT (h.slot_hold_id = ? AND h.hold_token = ?) "
                    : " ";
            String sql = hasWindow
                    ? "SELECT s.slot_id, s.slot_code, s.slot_type, "
                    + "CASE WHEN LOWER(LTRIM(RTRIM(s.status))) IN ('maintenance','out of service') THEN s.status "
                    + "WHEN EXISTS (SELECT 1 FROM dbo.Booking b WHERE b.slot_id = s.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND b.target_time < DATEADD(minute, ?, ?) "
                    + "AND DATEADD(minute, -?, ?) < COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time))) "
                    + "THEN 'Reserved' "
                    + "WHEN EXISTS (SELECT 1 FROM dbo.Ticket t JOIN dbo.Booking b ON t.booking_id = b.booking_id "
                    + "WHERE b.slot_id = s.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED')) "
                    + "THEN 'Reserved' "
                    + "WHEN EXISTS (SELECT 1 FROM dbo.Slot_hold h "
                    + "WHERE h.slot_id = s.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(h.status))) = 'active' AND h.hold_until > GETDATE() "
                    + "AND h.arrival_time < DATEADD(minute, ?, ?) "
                    + "AND DATEADD(minute, -?, ?) < h.departure_time"
                    + ownHoldExclusion
                    + ") THEN 'Reserved' ELSE 'Empty' END"
                    + locationCols
                    + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON s.area_id = a.area_id"
                    + locationJoins
                    + activeFilter
                    + "ORDER BY b.code, a.area_code, s.slot_code"
                    : "SELECT s.slot_id, s.slot_code, s.slot_type, s.status"
                    + locationCols
                    + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON s.area_id = a.area_id"
                    + locationJoins
                    + activeFilter
                    + "ORDER BY b.code, a.area_code, s.slot_code";
            Query query = em.createNativeQuery(sql);
            if (hasWindow) {
                query.setParameter(1, bufferMin);
                query.setParameter(2, departureTime);
                query.setParameter(3, bufferMin);
                query.setParameter(4, arrivalTime);
                // Slot_hold window overlap check (same formula as /payment/hold)
                query.setParameter(5, bufferMin);
                query.setParameter(6, departureTime);
                query.setParameter(7, bufferMin);
                query.setParameter(8, arrivalTime);
                if (ownHoldId != null && ownHoldToken != null) {
                    query.setParameter(9, ownHoldId);
                    query.setParameter(10, ownHoldToken);
                }
            }
            List rows = query.getResultList();
            List<String[]> result = new ArrayList<String[]>();
            for (Object rowObj : rows) {
                Object[] row = (Object[]) rowObj;
                // [slotId, slotCode, slotType, status, areaId, areaCode, mapLayout,
                //  floorId, floorName, floorCode, buildingId, buildingCode, buildingName]
                result.add(new String[] {
                    string(row[0]), string(row[1]), string(row[2]),
                    string(row[3]).isEmpty() ? "Empty" : string(row[3]),
                    string(row[4]), string(row[5]),
                    row.length > 6 && row[6] != null ? row[6].toString() : "STANDARD_CAR",
                    string(row[7]), string(row[8]), string(row[9]),
                    string(row[10]), string(row[11]), string(row[12])
                });
            }
            return result;
        } finally {
            em.close();
        }
    }

    /**
     * Returns a batch of auto-pick candidate slots for a customer booking.
     *
     * <p>Reference algorithm: {@link #findRelocatableSlots}. A slot qualifies
     * when it is physically empty/available, active, vehicle-type compatible,
     * has no live booking overlapping the padded window, and is not in the
     * excluded list. Rows are
     * {@code [slotId, slotCode, areaId, areaCode, floorId, floorName, buildingName, slotType,
     * buildingId, buildingCode, floorCode, mapLayout, status]}
     * ordered by area code then slot code, limited to {@code limit}.</p>
     *
     * @param vehicleTypeId the customer's vehicle type
     * @param arrivalTime booking window start
     * @param departureTime booking window end
     * @param excludeSlotIds slot ids the customer already rejected (may be null/empty)
     * @param limit maximum number of candidates to return
     * @return candidate rows
     */
    public List<Object[]> findAutoPickSlots(Integer vehicleTypeId, Date arrivalTime,
            Date departureTime, List<Integer> excludeSlotIds, int limit) {
        EntityManager em = getEntityManager();
        try {
            int bufferMin = 5;
            try {
                String bufStr = JpaFactory.getSystemConfigController()
                        .getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
                if (bufStr != null && !bufStr.trim().isEmpty()) {
                    bufferMin = Math.max(0, Integer.parseInt(bufStr.trim()));
                }
            } catch (Exception e) { /* fallback to 5 */ }
            Date paddedStart = new Date(arrivalTime.getTime() - bufferMin * 60_000L);
            Date paddedEnd = new Date(departureTime.getTime() + bufferMin * 60_000L);

            StringBuilder sql = new StringBuilder();
            sql.append("SELECT s.slot_id, s.slot_code, a.area_id, a.area_code, a.floor_id, ")
               .append("COALESCE(f.name, f.floor_code, ''), COALESCE(b.name, ''), s.slot_type, ")
               .append("COALESCE(b.building_id, 0), COALESCE(b.code, ''), COALESCE(f.floor_code, ''), ")
               .append("COALESCE(a.map_layout, 'STANDARD_CAR'), s.status ")
               .append("FROM dbo.Parking_slot s ")
               .append("JOIN dbo.Parking_area a ON s.area_id = a.area_id ")
               .append("LEFT JOIN dbo.Floor f ON a.floor_id = f.floor_id ")
               .append("LEFT JOIN dbo.Building b ON f.building_id = b.building_id ")
               .append("WHERE LOWER(LTRIM(RTRIM(s.status))) IN ('empty','available') ")
               .append("AND COALESCE(s.is_active, 1) = 1 ")
               .append("AND COALESCE(a.is_active, 1) = 1 ")
               .append("AND UPPER(LTRIM(RTRIM(COALESCE(a.status, 'ACTIVE')))) = 'ACTIVE' ")
               .append("AND UPPER(LTRIM(RTRIM(COALESCE(f.status, 'ACTIVE')))) = 'ACTIVE' ")
               .append("AND UPPER(LTRIM(RTRIM(COALESCE(b.status, 'ACTIVE')))) = 'ACTIVE' ")
               .append("AND (s.vehicle_type_id = ?1 ")
               .append("     OR (s.vehicle_type_id IS NULL AND LOWER(LTRIM(RTRIM(s.slot_type))) = ")
               .append("         LOWER((SELECT vt.type_name FROM dbo.Vehicle_type vt WHERE vt.vehicle_type_id = ?2)))) ")
               .append("AND NOT EXISTS (")
               .append("    SELECT 1 FROM dbo.Booking bk ")
               .append("    WHERE bk.slot_id = s.slot_id ")
               .append("    AND LOWER(LTRIM(RTRIM(bk.status))) IN ('active','occupied','pending-approval','needs-review') ")
               .append("    AND bk.target_time < ?3 ")
               .append("    AND COALESCE(bk.departure_time, DATEADD(hour, 2, bk.target_time)) > ?4")
               .append(") ")
               .append("AND NOT EXISTS (")
               .append("    SELECT 1 FROM dbo.Ticket t JOIN dbo.Booking bk2 ON t.booking_id = bk2.booking_id ")
               .append("    WHERE bk2.slot_id = s.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL ")
               .append("    AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED')")
               .append(") ")
               .append("AND NOT EXISTS (")
               .append("    SELECT 1 FROM dbo.Slot_hold sh ")
               .append("    WHERE sh.slot_id = s.slot_id ")
               .append("    AND LOWER(LTRIM(RTRIM(sh.status))) = 'active' ")
               .append("    AND sh.hold_until > GETDATE() ")
               .append("    AND sh.arrival_time < ?3 ")
               .append("    AND sh.departure_time > ?4")
               .append(") ");
            if (excludeSlotIds != null && !excludeSlotIds.isEmpty()) {
                sql.append("AND s.slot_id NOT IN (");
                for (int i = 0; i < excludeSlotIds.size(); i++) {
                    if (i > 0) sql.append(',');
                    sql.append('?').append(5 + i);
                }
                sql.append(") ");
            }
            sql.append("ORDER BY a.area_code, s.slot_code");

            Query query = em.createNativeQuery(sql.toString());
            query.setParameter(1, vehicleTypeId);
            query.setParameter(2, vehicleTypeId);
            query.setParameter(3, paddedEnd);
            query.setParameter(4, paddedStart);
            if (excludeSlotIds != null && !excludeSlotIds.isEmpty()) {
                for (int i = 0; i < excludeSlotIds.size(); i++) {
                    query.setParameter(5 + i, excludeSlotIds.get(i));
                }
            }
            query.setMaxResults(limit);
            List rows = query.getResultList();
            List<Object[]> result = new ArrayList<Object[]>();
            for (Object rowObj : rows) {
                result.add((Object[]) rowObj);
            }
            return result;
        } finally {
            em.close();
        }
    }

    /**
     * Converts a value to string.
     *
     * @param value raw value
     * @return string or empty
     */
    private String string(Object value) {
        return value == null ? "" : value.toString();
    }

    // ---------- Relocate auto-suggest (used by BookingOpsController) ----------

    /**
     * Returns empty, non-conflicting slots that match a vehicle type and can be
     * used as a relocation destination.
     *
     * <p>Each row is {@code [slotId (Integer), slotCode (String), areaCode (String),
     * floorId (Integer)]}. A slot qualifies only when it is physically empty, not
     * the vehicle's own current slot, active, of the matching vehicle type, and
     * has no live booking overlapping the supplied session window. When
     * {@code sameFloor} is {@code true}, only slots on the supplied floor are
     * returned.</p>
     *
     * @param vehicleTypeId the booking's vehicle type
     * @param currentSlotId the vehicle's current slot (excluded)
     * @param floorId the current floor, or {@code null}
     * @param windowStart the padded session window start
     * @param windowEnd the padded session window end
     * @param sameFloor whether to restrict results to {@code floorId}
     * @return matching slots ordered by area code then slot code
     */
    public List<Object[]> findRelocatableSlots(Integer vehicleTypeId, Integer currentSlotId,
            Integer floorId, Date windowStart, Date windowEnd, boolean sameFloor) {
        EntityManager em = getEntityManager();
        try {
            String sql = "SELECT s.slot_id, s.slot_code, a.area_code, a.floor_id "
                    + "FROM dbo.Parking_slot s "
                    + "JOIN dbo.Parking_area a ON s.area_id = a.area_id "
                    + "LEFT JOIN dbo.Floor f ON a.floor_id = f.floor_id "
                    + "LEFT JOIN dbo.Building b ON f.building_id = b.building_id "
                    + "WHERE LOWER(LTRIM(RTRIM(s.status))) IN ('empty','available') "
                    + "AND s.slot_id <> ?1 "
                    + "AND COALESCE(s.is_active, 1) = 1 "
                    + "AND COALESCE(a.is_active, 1) = 1 "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(a.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(f.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(b.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND (?2 = 0 OR a.floor_id = ?3) "
                    + "AND (s.vehicle_type_id = ?4 "
                    + "     OR (s.vehicle_type_id IS NULL AND LOWER(LTRIM(RTRIM(s.slot_type))) = "
                    + "         LOWER((SELECT vt.type_name FROM dbo.Vehicle_type vt WHERE vt.vehicle_type_id = ?5)))) "
                    + "AND NOT EXISTS ("
                    + "    SELECT 1 FROM dbo.Booking b "
                    + "    WHERE b.slot_id = s.slot_id "
                    + "    AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "    AND b.target_time < ?6 "
                    + "    AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > ?7"
                    + ") "
                    + "ORDER BY a.area_code, s.slot_code";
            Query query = em.createNativeQuery(sql);
            query.setParameter(1, currentSlotId);
            query.setParameter(2, sameFloor ? 1 : 0);
            query.setParameter(3, floorId);
            query.setParameter(4, vehicleTypeId);
            query.setParameter(5, vehicleTypeId);
            query.setParameter(6, windowEnd);
            query.setParameter(7, windowStart);
            List rows = query.getResultList();
            List<Object[]> result = new ArrayList<Object[]>();
            for (Object rowObj : rows) {
                result.add((Object[]) rowObj);
            }
            return result;
        } finally {
            em.close();
        }
    }

    // ---------- Slot operational state queries (used by SlotOperationalStateController) ----------

    /**
     * Returns every parking slot enriched with live-booking information for the
     * staff operational dashboard.
     *
     * <p>Each row is {@code [slotId (Integer), slotCode (String), slotType (String),
     * status (String), areaCode (String), hasLiveBooking (Integer, 0/1),
     * customerEmail (String)]}.
     * Uses {@link SQLCommands#SLOT_OPERATIONAL_LIST}.</p>
     *
     * @return a list of {@code Object[7]} rows ordered by area code then slot code
     */
    public List<Object[]> getSlotOperationalList() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(SQLCommands.SLOT_OPERATIONAL_LIST, Object[].class)
                .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Finds the most recent active or occupied booking for a given parking slot.
     * Uses {@link SQLCommands#LIVE_BOOKING_BY_SLOT}.
     *
     * @param slotId the parking slot identifier
     * @return the live booking, or {@code null} if none exists
     */
    public Booking findLiveBookingBySlot(Integer slotId) {
        EntityManager em = getEntityManager();
        try {
            List<Booking> results = em.createQuery(SQLCommands.LIVE_BOOKING_BY_SLOT, Booking.class)
                    .setParameter("slotId", slotId)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    /**
     * Finds an empty slot of the same type as the given slot that has no
     * conflicting live bookings. Uses {@link SQLCommands#FIND_COMPATIBLE_EMPTY_SLOT}.
     *
     * @param slotId the reference slot whose type to match
     * @return a compatible empty slot, or {@code null} if none is available
     */
    public Parkingslot findCompatibleEmptySlot(Integer slotId) {
        EntityManager em = getEntityManager();
        try {
            List<Parkingslot> results = em.createQuery(
                    SQLCommands.FIND_COMPATIBLE_EMPTY_SLOT, Parkingslot.class)
                    .setParameter("slotId", slotId)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    /**
     * Updates a parking slot's operational state within a single transaction,
     * handling booking relocation or cancellation when the slot is placed into
     * maintenance.
     *
     * <p>When the new state is {@code Maintenance} and an active booking exists:
     * <ul>
     *   <li>If the booking is occupied, the operation is refused (manual
     *       relocation required).</li>
     *   <li>If the booking is active, the method tries to find a compatible
     *       empty replacement slot. On success the booking is relocated; on
     *       failure the booking is cancelled and associated tickets/payments
     *       are updated.</li>
     * </ul>
     * The caller receives a {@link SlotStateChangeResult} that describes what
     * happened so that email notifications can be sent.</p>
     *
     * <p>Uses {@link SQLCommands#CANCEL_TICKETS_FOR_BOOKING},
     * {@link SQLCommands#MARK_PAYMENTS_REFUND_FOR_BOOKING}, and
     * {@link SQLCommands#INSERT_SLOT_STATE_AUDIT}.</p>
     *
     * @param slotId   the parking slot to update
     * @param newState the target operational state (e.g. "Empty", "Maintenance")
     * @param reason   the staff-provided reason for the change (max 500 chars)
     * @param staffId  the staff member performing the operation
     * @return a result describing the outcome of the state change
     */
    public SlotStateChangeResult updateSlotOperationalState(Integer slotId, String newState,
            String reason, Integer staffId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();

            Parkingslot slot = em.find(Parkingslot.class, slotId);
            if (slot == null) {
                rollbackIfActive(em);
                return SlotStateChangeResult.failure("SLOT_NOT_FOUND", "Slot not found.");
            }

            String oldState = slot.getStatus();
            String bookingAction = "none";
            Integer affectedBookingId = null;
            String affectedCustomerEmail = null;
            String affectedCustomerName = null;
            String bookingCancellationReason = null;
            String bookingEditReason = null;
            String oldSlotCode = slot.getSlotCode();
            String replacementSlotCode = null;

            if ("Maintenance".equals(newState)) {
                Booking liveBooking = findLiveBookingInTx(em, slotId);

                if (liveBooking != null) {
                    affectedBookingId = liveBooking.getBookingId();
                    affectedCustomerEmail = liveBooking.getCustomerEmail();
                    affectedCustomerName = liveBooking.getCustomerName();

                    if ("occupied".equalsIgnoreCase(liveBooking.getStatus())) {
                        rollbackIfActive(em);
                        return SlotStateChangeResult.failure("SLOT_OCCUPIED",
                                "An occupied vehicle must be relocated manually before "
                                + "changing this slot state.");
                    }

                    // Booking is active — try to relocate or cancel
                    Parkingslot replacement = findCompatibleEmptySlotInTx(em, slotId, slot.getSlotType());

                    if (replacement != null) {
                        // Relocate: reserve replacement and reassign booking
                        replacement.setStatus("Reserved");
                        String detail = "Automatic maintenance relocation: " + oldSlotCode
                                + " -> " + replacement.getSlotCode() + "; reason=" + reason;
                        liveBooking.setSlotId(replacement);
                        liveBooking.setEditReason(detail);
                        bookingEditReason = detail;
                        bookingAction = "relocated";
                        replacementSlotCode = replacement.getSlotCode();
                    } else {
                        // Cancel: no compatible replacement available
                        String cancellation = "System cancellation: assigned slot entered "
                                + "maintenance and no compatible replacement was available";
                        liveBooking.setStatus("canceled");
                        liveBooking.setCancellationReason(cancellation);
                        bookingCancellationReason = cancellation;
                        bookingAction = "cancelled";

                        // Cancel associated tickets
                        em.createQuery(SQLCommands.CANCEL_TICKETS_FOR_BOOKING)
                                .setParameter("bookingId", affectedBookingId)
                                .executeUpdate();

                        // Mark payments for refund
                        em.createQuery(SQLCommands.MARK_PAYMENTS_REFUND_FOR_BOOKING)
                                .setParameter("bookingId", affectedBookingId)
                                .executeUpdate();
                    }
                }
            }

            // Update the slot status
            slot.setStatus(newState);

            // Insert audit log
            em.createNativeQuery(SQLCommands.INSERT_SLOT_STATE_AUDIT)
                    .setParameter(1, staffId)
                    .setParameter(2, "SLOT_STATE_UPDATE")
                    .setParameter(3, "Parking_slot")
                    .setParameter(4, String.valueOf(slotId))
                    .setParameter(5, newState + " - " + reason)
                    .executeUpdate();

            em.getTransaction().commit();

            return SlotStateChangeResult.success(bookingAction, affectedBookingId,
                    affectedCustomerEmail, affectedCustomerName, bookingCancellationReason,
                    bookingEditReason, oldSlotCode, replacementSlotCode);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Finds a live (active or occupied) booking for a slot within an active
     * transaction.
     *
     * @param em     the active entity manager
     * @param slotId the parking slot identifier
     * @return the live booking, or {@code null}
     */
    private Booking findLiveBookingInTx(EntityManager em, Integer slotId) {
        List<Booking> results = em.createQuery(SQLCommands.LIVE_BOOKING_BY_SLOT, Booking.class)
                .setParameter("slotId", slotId)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    /**
     * Finds a compatible empty slot of the same type within an active transaction.
     *
     * @param em       the active entity manager
     * @param slotId   the reference slot to exclude and match type against
     * @param slotType the slot type to match (from the reference slot)
     * @return a compatible empty slot, or {@code null}
     */
    private Parkingslot findCompatibleEmptySlotInTx(EntityManager em, Integer slotId, String slotType) {
        List<Parkingslot> results = em.createQuery(
                SQLCommands.FIND_COMPATIBLE_EMPTY_SLOT, Parkingslot.class)
                .setParameter("slotId", slotId)
                .setMaxResults(1)
                .getResultList();
        return results.isEmpty() ? null : results.get(0);
    }

    /**
     * Rolls back the transaction if it is still active.
     *
     * @param em the entity manager whose transaction may need rollback
     */
    private void rollbackIfActive(EntityManager em) {
        if (em.getTransaction().isActive()) {
            em.getTransaction().rollback();
        }
    }

    /**
     * Typed outcome of a slot operational state change, returned to the
     * controller so it can send appropriate email notifications.
     */
    public static final class SlotStateChangeResult {
        private final boolean success;
        private final String code;
        private final String message;
        private final String bookingAction;
        private final Integer affectedBookingId;
        private final String customerEmail;
        private final String customerName;
        private final String cancellationReason;
        private final String editReason;
        private final String oldSlotCode;
        private final String replacementSlotCode;

        private SlotStateChangeResult(boolean success, String code, String message,
                String bookingAction, Integer affectedBookingId, String customerEmail,
                String customerName, String cancellationReason, String editReason,
                String oldSlotCode, String replacementSlotCode) {
            this.success = success;
            this.code = code;
            this.message = message;
            this.bookingAction = bookingAction;
            this.affectedBookingId = affectedBookingId;
            this.customerEmail = customerEmail;
            this.customerName = customerName;
            this.cancellationReason = cancellationReason;
            this.editReason = editReason;
            this.oldSlotCode = oldSlotCode;
            this.replacementSlotCode = replacementSlotCode;
        }

        /** @return whether the state change succeeded */
        public boolean isSuccess() { return success; }

        /** @return the stable error code, or {@code null} on success */
        public String getCode() { return code; }

        /** @return a user-safe operation message */
        public String getMessage() { return message; }

        /** @return the action taken on the affected booking ("none", "relocated", "cancelled") */
        public String getBookingAction() { return bookingAction; }

        /** @return the affected booking identifier, or {@code null} */
        public Integer getAffectedBookingId() { return affectedBookingId; }

        /** @return the affected customer's email, or {@code null} */
        public String getCustomerEmail() { return customerEmail; }

        /** @return the affected customer's name, or {@code null} */
        public String getCustomerName() { return customerName; }

        /** @return the cancellation reason, or {@code null} */
        public String getCancellationReason() { return cancellationReason; }

        /** @return the booking edit reason, or {@code null} */
        public String getEditReason() { return editReason; }

        /** @return the original slot code before the change */
        public String getOldSlotCode() { return oldSlotCode; }

        /** @return the replacement slot code, or {@code null} */
        public String getReplacementSlotCode() { return replacementSlotCode; }

        /**
         * Creates a successful result.
         *
         * @param bookingAction     the action taken on the booking
         * @param affectedBookingId the affected booking, or {@code null}
         * @param customerEmail     the customer email, or {@code null}
         * @param customerName      the customer name, or {@code null}
         * @param cancellationReason the cancellation reason, or {@code null}
         * @param editReason        the edit reason, or {@code null}
         * @param oldSlotCode       the original slot code
         * @param replacementSlotCode the replacement slot code, or {@code null}
         * @return the successful result
         */
        public static SlotStateChangeResult success(String bookingAction,
                Integer affectedBookingId, String customerEmail, String customerName,
                String cancellationReason, String editReason, String oldSlotCode,
                String replacementSlotCode) {
            return new SlotStateChangeResult(true, null, null, bookingAction,
                    affectedBookingId, customerEmail, customerName,
                    cancellationReason, editReason, oldSlotCode, replacementSlotCode);
        }

        /**
         * Creates a failed result.
         *
         * @param code    a stable error code
         * @param message a user-safe error message
         * @return the failed result
         */
        public static SlotStateChangeResult failure(String code, String message) {
            return new SlotStateChangeResult(false, code, message, "none",
                    null, null, null, null, null, null, null);
        }
    }

}
