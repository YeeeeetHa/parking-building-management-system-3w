package dao;

import constants.SQLCommands;
import dao.exceptions.IllegalOrphanException;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Booking;
import dto.Parkingarea;
import dto.Parkingslot;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Query;
import utils.JpaFactory;

/**
 * JPA controller for {@link Parkingslot}.
 */
public class ParkingslotJpaController extends BaseJpaDao<Parkingslot, Integer> {

    private static final String ACTIVE_HIERARCHY_FILTER =
            "COALESCE(s.is_active, 1) = 1 "
            + "AND COALESCE(a.is_active, 1) = 1 "
            + "AND UPPER(LTRIM(RTRIM(COALESCE(a.status, 'ACTIVE')))) = 'ACTIVE' "
            + "AND UPPER(LTRIM(RTRIM(COALESCE(f.status, 'ACTIVE')))) = 'ACTIVE' "
            + "AND UPPER(LTRIM(RTRIM(COALESCE(b.status, 'ACTIVE')))) = 'ACTIVE' ";

    public ParkingslotJpaController(EntityManagerFactory emf) {
        super(emf, Parkingslot.class);
    }

    public void create(Parkingslot parkingslot) throws PreexistingEntityException, Exception {
        try {
            inTxVoid(em -> {
                if (parkingslot.getAreaId() != null && parkingslot.getAreaId().getAreaId() != null) {
                    parkingslot.setAreaId(em.getReference(Parkingarea.class, parkingslot.getAreaId().getAreaId()));
                }
                em.persist(parkingslot);
            });
        } catch (Exception ex) {
            if (parkingslot.getSlotId() != null && findParkingslot(parkingslot.getSlotId()) != null) {
                throw new PreexistingEntityException("Parkingslot " + parkingslot + " already exists.", ex);
            }
            throw ex;
        }
    }

    public void editNative(Parkingslot parkingslot) throws Exception {
        if (parkingslot == null || parkingslot.getSlotId() == null) {
            throw new IllegalArgumentException("Parking slot or slot ID cannot be null for editNative");
        }
        nativeUpdate(
                "UPDATE dbo.Parking_slot SET slot_code = ?, slot_type = ?, status = ?, is_active = ?, "
                + "area_id = ?, vehicle_type_id = ?, rate_plan_id = ? WHERE slot_id = ?",
                parkingslot.getSlotCode(),
                parkingslot.getSlotType(),
                parkingslot.getStatus(),
                Boolean.TRUE.equals(parkingslot.getIsActive()) ? 1 : 0,
                parkingslot.getAreaId() != null ? parkingslot.getAreaId().getAreaId() : null,
                parkingslot.getVehicleTypeId() != null ? parkingslot.getVehicleTypeId().getVehicleTypeId() : null,
                parkingslot.getRatePlanId() != null ? parkingslot.getRatePlanId().getRuleId() : null,
                parkingslot.getSlotId());
        if (emf.getCache() != null) {
            emf.getCache().evict(Parkingslot.class);
        }
    }

    public Map<Integer, Map<String, Object>> findUpcomingBookingsRadar(int hoursAhead) {
        Map<Integer, Map<String, Object>> radarMap = new HashMap<Integer, Map<String, Object>>();
        try {
            List<Object[]> rows = nativeRows(
                    "SELECT b.slot_id, b.booking_id, b.target_time, b.departure_time, "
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
                    + "ORDER BY CASE WHEN b.target_time <= GETDATE() THEN 0 ELSE 1 END ASC, b.target_time ASC",
                    hoursAhead);
            for (Object[] r : rows) {
                if (r[0] == null) continue;
                Integer slotId = toNullableInt(r[0]);
                if (!radarMap.containsKey(slotId)) {
                    Map<String, Object> item = new LinkedHashMap<String, Object>();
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
                    Map<String, Object> item = radarMap.get(slotId);
                    item.put("totalBookings", toInt(item.get("totalBookings")) + 1);
                }
            }
        } catch (Exception ignored) {
        }
        return radarMap;
    }

    public Map<String, Object> findLiveSlotSession(Integer slotId) {
        if (slotId == null) return null;
        Object[] r = nativeSingleRow(
                "SELECT TOP 1 b.booking_id, COALESCE(b.status, t.status, s.status) AS booking_status, "
                + "COALESCE(t.entry_time, b.target_time, b.created_at) AS start_time, "
                + "COALESCE(b.departure_time, t.check_out_time, t.expected_check_out_at) AS end_time, "
                + "t.ticket_id, t.ticket_code, t.entry_time, t.status AS ticket_status, "
                + "COALESCE(b.customer_id, v.customer_id) AS customer_id, "
                + "COALESCE(b.customer_name, c.name, 'Guest Customer') AS customer_name, "
                + "COALESCE(b.customer_email, c.email, '') AS customer_email, "
                + "COALESCE(t.license_plate_snapshot, b.license_plate, v.license_plate, 'N/A') AS license_plate, "
                + "COALESCE(vt.type_name, s.slot_type, 'Standard') AS vehicle_type_name, "
                + "s.slot_code, s.status AS slot_status, "
                + "COALESCE(b.source_type, t.ticket_type, 'STANDARD') AS source_type, "
                + "COALESCE(b.payment_method, 'Cash') AS payment_method, "
                + "CASE WHEN (t.ticket_id IS NOT NULL AND t.check_out_time IS NULL AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED', 'EXPIRED')) THEN CAST(0 AS bit) "
                + "  WHEN (b.booking_id IS NOT NULL AND UPPER(LTRIM(RTRIM(COALESCE(b.status, '')))) IN ('OCCUPIED', 'ACTIVE', 'CONFIRMED', 'PENDING') AND (b.departure_time IS NULL OR b.departure_time >= DATEADD(minute, -15, GETDATE()))) THEN CAST(0 AS bit) "
                + "  ELSE CAST(1 AS bit) END AS is_historical, "
                + "CASE WHEN mp.pass_id IS NOT NULL THEN CAST(1 AS bit) ELSE CAST(0 AS bit) END AS has_monthly_pass, "
                + "mp.pass_code AS monthly_pass_code, mpp.plan_name AS monthly_pass_plan "
                + "FROM dbo.Parking_slot s "
                + "LEFT JOIN dbo.Booking b ON b.slot_id = s.slot_id "
                + "LEFT JOIN dbo.Ticket t ON t.booking_id = b.booking_id "
                + "LEFT JOIN dbo.Vehicle v ON (v.vehicle_id = t.vehicle_id OR (v.license_plate = COALESCE(t.license_plate_snapshot, b.license_plate) AND v.license_plate IS NOT NULL)) "
                + "LEFT JOIN dbo.Customer c ON c.customer_id = COALESCE(b.customer_id, v.customer_id) "
                + "LEFT JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = COALESCE(b.vehicle_type_id, s.vehicle_type_id) "
                + "LEFT JOIN dbo.Monthly_pass mp ON mp.status = 'ACTIVE' AND GETDATE() BETWEEN mp.start_date AND mp.end_date "
                + "  AND (mp.license_plate = COALESCE(t.license_plate_snapshot, b.license_plate, v.license_plate) OR (COALESCE(b.customer_id, v.customer_id) IS NOT NULL AND mp.customer_id = COALESCE(b.customer_id, v.customer_id))) "
                + "LEFT JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                + "WHERE s.slot_id = ? "
                + "ORDER BY is_historical ASC, "
                + "  CASE WHEN (t.ticket_id IS NOT NULL AND t.check_out_time IS NULL AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED', 'EXPIRED')) THEN 0 ELSE 1 END ASC, "
                + "  COALESCE(t.entry_time, b.target_time, b.created_at) DESC",
                slotId);
        if (r == null || (r[0] == null && r[4] == null && (r[11] == null || "N/A".equals(r[11])))) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("bookingId", r[0]);
        map.put("bookingStatus", trimmedOrNull(r[1]));
        map.put("startTime", toNullableStr(r[2]));
        map.put("endTime", toNullableStr(r[3]));
        map.put("ticketId", r[4]);
        map.put("ticketCode", trimmedOrNull(r[5]));
        map.put("entryTime", toNullableStr(r[6]));
        map.put("ticketStatus", trimmedOrNull(r[7]));
        map.put("customerId", r[8]);
        map.put("customerName", r[9] != null ? r[9].toString().trim() : "Unknown");
        map.put("customerEmail", toStr(r[10]).trim());
        map.put("licensePlate", r[11] != null ? r[11].toString().trim() : "N/A");
        map.put("vehicleTypeName", r[12] != null ? r[12].toString().trim() : "Standard");
        map.put("slotCode", toStr(r[13]).trim());
        map.put("slotStatus", toStr(r[14]).trim());
        map.put("sourceType", r[15] != null ? r[15].toString().trim() : "STANDARD");
        map.put("paymentMethod", r[16] != null ? r[16].toString().trim() : "Cash");
        map.put("isHistorical", r[17] != null && Boolean.parseBoolean(r[17].toString()));
        map.put("hasMonthlyPass", r[18] != null && Boolean.parseBoolean(r[18].toString()));
        map.put("monthlyPassCode", trimmedOrNull(r[19]));
        map.put("monthlyPassPlan", trimmedOrNull(r[20]));
        return map;
    }

    private static String trimmedOrNull(Object v) {
        return v == null ? null : v.toString().trim();
    }

    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        int status = inTx(em -> {
            Parkingslot slot = em.find(Parkingslot.class, id);
            if (slot == null) {
                return -1;
            }
            long bookingCount = querySingle(em,
                    "SELECT COUNT(b) FROM Booking b WHERE b.slotId.slotId = ?1", Long.class, id);
            if (bookingCount > 0) {
                return -2;
            }
            em.remove(slot);
            return 0;
        });
        if (status == -1) {
            throw new NonexistentEntityException("The parkingslot with id " + id + " no longer exists.");
        }
        if (status == -2) {
            throw new IllegalOrphanException(Collections.singletonList(
                    "Cannot destroy Parkingslot " + id + " while bookings reference it."));
        }
    }

    public List<Parkingslot> findParkingslotEntities() {
        return findAllEntities();
    }

    public Parkingslot findParkingslot(Integer id) {
        return findById(id);
    }

    public int[] getSlotSummaryTotals() {
        Object[] row = nativeSingleRow(SQLCommands.SLOT_SUMMARY_TOTALS);
        if (row == null) return new int[]{0, 0, 0};
        return new int[]{toInt(row[0]), toInt(row[1]), toInt(row[2])};
    }

    public int[] getHorizonReservationCounts() {
        try {
            Object[] row = nativeSingleRow(
                    "SELECT "
                    + "COALESCE(SUM(CASE WHEN b.target_time <= DATEADD(minute, 30, GETDATE()) AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) >= DATEADD(minute, -15, GETDATE()) THEN 1 ELSE 0 END), 0), "
                    + "COALESCE(SUM(CASE WHEN b.target_time > DATEADD(minute, 30, GETDATE()) AND b.target_time <= DATEADD(hour, 24, GETDATE()) THEN 1 ELSE 0 END), 0), "
                    + "COALESCE(SUM(CASE WHEN b.target_time > DATEADD(hour, 24, GETDATE()) THEN 1 ELSE 0 END), 0) "
                    + "FROM dbo.Booking b "
                    + "WHERE LOWER(LTRIM(RTRIM(b.status))) IN ('active', 'confirmed') "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = b.booking_id AND t.check_out_time IS NOT NULL)");
            if (row != null) {
                return new int[]{toInt(row[0]), toInt(row[1]), toInt(row[2])};
            }
        } catch (Exception ignored) {
        }
        return new int[]{0, 0, 0};
    }

    public List<Object[]> getSlotZoneBreakdown() {
        return nativeRows(SQLCommands.SLOT_SUMMARY_ZONE_BREAKDOWN);
    }

    public List<Object[]> getSlotStatuses() {
        return queryList(SQLCommands.SLOT_STATUS_ALL, Object[].class);
    }

    public List<String[]> getAllSlotsForMap(Date arrivalTime, Date departureTime,
            Integer ownHoldId, String ownHoldToken) {
        boolean hasWindow = arrivalTime != null && departureTime != null;
        int bufferMin = turnaroundBufferMinutes();
        String locationCols = ", s.area_id, a.area_code, COALESCE(a.map_layout, 'STANDARD_CAR'), "
                + "a.floor_id, COALESCE(f.name, f.floor_code, ''), f.floor_code, "
                + "f.building_id, b.code, COALESCE(b.name, '') ";
        String locationJoins = " LEFT JOIN dbo.Floor f ON a.floor_id = f.floor_id "
                + "LEFT JOIN dbo.Building b ON f.building_id = b.building_id ";
        String activeFilter = " WHERE " + ACTIVE_HIERARCHY_FILTER
                + "AND LOWER(LTRIM(RTRIM(COALESCE(s.status, '')))) <> 'removed' ";
        String ownHoldExclusion = (ownHoldId != null && ownHoldToken != null)
                ? " AND NOT (h.slot_hold_id = ? AND h.hold_token = ?) " : " ";

        String sql = hasWindow
                ? "SELECT s.slot_id, s.slot_code, s.slot_type, "
                + "CASE WHEN LOWER(LTRIM(RTRIM(s.status))) IN ('maintenance','out of service') THEN s.status "
                + "WHEN EXISTS (SELECT 1 FROM dbo.Booking b WHERE b.slot_id = s.slot_id "
                + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                + "AND b.target_time < DATEADD(minute, ?, ?) "
                + "AND DATEADD(minute, -?, ?) < COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time))) THEN 'Reserved' "
                + "WHEN EXISTS (SELECT 1 FROM dbo.Ticket t JOIN dbo.Booking b ON t.booking_id = b.booking_id "
                + "WHERE b.slot_id = s.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED')) THEN 'Reserved' "
                + "WHEN EXISTS (SELECT 1 FROM dbo.Slot_hold h WHERE h.slot_id = s.slot_id "
                + "AND LOWER(LTRIM(RTRIM(h.status))) = 'active' AND h.hold_until > GETDATE() "
                + "AND h.arrival_time < DATEADD(minute, ?, ?) "
                + "AND DATEADD(minute, -?, ?) < h.departure_time" + ownHoldExclusion + ") THEN 'Reserved' "
                + "ELSE 'Empty' END" + locationCols
                + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON s.area_id = a.area_id"
                + locationJoins + activeFilter + "ORDER BY b.code, a.area_code, s.slot_code"
                : "SELECT s.slot_id, s.slot_code, s.slot_type, s.status" + locationCols
                + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON s.area_id = a.area_id"
                + locationJoins + activeFilter + "ORDER BY b.code, a.area_code, s.slot_code";

        List<Object> params = new ArrayList<Object>();
        if (hasWindow) {
            params.add(bufferMin);
            params.add(departureTime);
            params.add(bufferMin);
            params.add(arrivalTime);
            params.add(bufferMin);
            params.add(departureTime);
            params.add(bufferMin);
            params.add(arrivalTime);
            if (ownHoldId != null && ownHoldToken != null) {
                params.add(ownHoldId);
                params.add(ownHoldToken);
            }
        }
        List<Object[]> rows = nativeRows(sql, params.toArray());
        List<String[]> result = new ArrayList<String[]>(rows.size());
        for (Object[] row : rows) {
            result.add(new String[]{
                toStr(row[0]), toStr(row[1]), toStr(row[2]),
                toStr(row[3]).isEmpty() ? "Empty" : toStr(row[3]),
                toStr(row[4]), toStr(row[5]),
                row[6] != null ? row[6].toString() : "STANDARD_CAR",
                toStr(row[7]), toStr(row[8]), toStr(row[9]),
                toStr(row[10]), toStr(row[11]), toStr(row[12])
            });
        }
        return result;
    }

    public List<Object[]> findAutoPickSlots(Integer vehicleTypeId, Date arrivalTime,
            Date departureTime, List<Integer> excludeSlotIds, int limit) {
        int bufferMin = turnaroundBufferMinutes();
        Date paddedStart = new Date(arrivalTime.getTime() - bufferMin * 60_000L);
        Date paddedEnd = new Date(departureTime.getTime() + bufferMin * 60_000L);

        StringBuilder sql = new StringBuilder(
                "SELECT s.slot_id, s.slot_code, a.area_id, a.area_code, a.floor_id, "
                + "COALESCE(f.name, f.floor_code, ''), COALESCE(b.name, ''), s.slot_type, "
                + "COALESCE(b.building_id, 0), COALESCE(b.code, ''), COALESCE(f.floor_code, ''), "
                + "COALESCE(a.map_layout, 'STANDARD_CAR'), s.status "
                + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON s.area_id = a.area_id "
                + "LEFT JOIN dbo.Floor f ON a.floor_id = f.floor_id "
                + "LEFT JOIN dbo.Building b ON f.building_id = b.building_id "
                + "WHERE LOWER(LTRIM(RTRIM(s.status))) IN ('empty','available') AND " + ACTIVE_HIERARCHY_FILTER
                + "AND (s.vehicle_type_id = ?1 OR (s.vehicle_type_id IS NULL AND LOWER(LTRIM(RTRIM(s.slot_type))) = "
                + "LOWER((SELECT vt.type_name FROM dbo.Vehicle_type vt WHERE vt.vehicle_type_id = ?2)))) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking bk WHERE bk.slot_id = s.slot_id "
                + "AND LOWER(LTRIM(RTRIM(bk.status))) IN ('active','occupied','pending-approval','needs-review') "
                + "AND bk.target_time < ?3 AND COALESCE(bk.departure_time, DATEADD(hour, 2, bk.target_time)) > ?4) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t JOIN dbo.Booking bk2 ON t.booking_id = bk2.booking_id "
                + "WHERE bk2.slot_id = s.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED')) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.Slot_hold sh WHERE sh.slot_id = s.slot_id "
                + "AND LOWER(LTRIM(RTRIM(sh.status))) = 'active' AND sh.hold_until > GETDATE() "
                + "AND sh.arrival_time < ?3 AND sh.departure_time > ?4) ");
        if (excludeSlotIds != null && !excludeSlotIds.isEmpty()) {
            sql.append("AND s.slot_id NOT IN (");
            for (int i = 0; i < excludeSlotIds.size(); i++) {
                if (i > 0) sql.append(',');
                sql.append('?').append(5 + i);
            }
            sql.append(") ");
        }
        sql.append("ORDER BY a.area_code, s.slot_code");

        return withEm(em -> {
            Query query = em.createNativeQuery(sql.toString())
                    .setParameter(1, vehicleTypeId)
                    .setParameter(2, vehicleTypeId)
                    .setParameter(3, paddedEnd)
                    .setParameter(4, paddedStart)
                    .setMaxResults(limit);
            if (excludeSlotIds != null) {
                for (int i = 0; i < excludeSlotIds.size(); i++) {
                    query.setParameter(5 + i, excludeSlotIds.get(i));
                }
            }
            List<?> raw = query.getResultList();
            List<Object[]> result = new ArrayList<Object[]>(raw.size());
            for (Object rowObj : raw) {
                result.add((Object[]) rowObj);
            }
            return result;
        });
    }

    public List<Object[]> findRelocatableSlots(Integer vehicleTypeId, Integer currentSlotId,
            Integer floorId, Date windowStart, Date windowEnd, boolean sameFloor) {
        return nativeRows(
                "SELECT s.slot_id, s.slot_code, a.area_code, a.floor_id "
                + "FROM dbo.Parking_slot s JOIN dbo.Parking_area a ON s.area_id = a.area_id "
                + "LEFT JOIN dbo.Floor f ON a.floor_id = f.floor_id "
                + "LEFT JOIN dbo.Building b ON f.building_id = b.building_id "
                + "WHERE LOWER(LTRIM(RTRIM(s.status))) IN ('empty','available') AND s.slot_id <> ?1 AND "
                + ACTIVE_HIERARCHY_FILTER
                + "AND (?2 = 0 OR a.floor_id = ?3) "
                + "AND (s.vehicle_type_id = ?4 OR (s.vehicle_type_id IS NULL AND LOWER(LTRIM(RTRIM(s.slot_type))) = "
                + "LOWER((SELECT vt.type_name FROM dbo.Vehicle_type vt WHERE vt.vehicle_type_id = ?5)))) "
                + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking b WHERE b.slot_id = s.slot_id "
                + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                + "AND b.target_time < ?6 AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > ?7) "
                + "ORDER BY a.area_code, s.slot_code",
                currentSlotId, sameFloor ? 1 : 0, floorId, vehicleTypeId, vehicleTypeId, windowEnd, windowStart);
    }

    public List<Object[]> getSlotOperationalList() {
        return queryList(SQLCommands.SLOT_OPERATIONAL_LIST, Object[].class);
    }

    public Booking findLiveBookingBySlot(Integer slotId) {
        return withEm(em -> {
            List<Booking> results = em.createQuery(SQLCommands.LIVE_BOOKING_BY_SLOT, Booking.class)
                    .setParameter("slotId", slotId)
                    .setMaxResults(1)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        });
    }

    private static int turnaroundBufferMinutes() {
        try {
            String bufStr = JpaFactory.get(SystemConfigJpaController.class).getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
            if (bufStr != null && !bufStr.trim().isEmpty()) {
                return Math.max(0, Integer.parseInt(bufStr.trim()));
            }
        } catch (Exception ignored) {
        }
        return 5;
    }
}
