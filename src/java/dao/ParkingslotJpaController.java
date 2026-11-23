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
import java.util.Locale;
import java.util.Map;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Query;
import utils.JpaFactory;

/**
 * JPA controller for {@link Parkingslot}.
 */
public class ParkingslotJpaController extends BaseJpaDao<Parkingslot, Integer> {

    private static final String ACTIVE_HIERARCHY_FILTER =
            "UPPER(BTRIM(COALESCE(s.status, 'EMPTY'))) <> 'DISABLED' "
            + "AND UPPER(BTRIM(COALESCE(a.status, 'ACTIVE'))) = 'ACTIVE' "
            + "AND UPPER(BTRIM(COALESCE(f.status, 'ACTIVE'))) = 'ACTIVE' "
            + "AND UPPER(BTRIM(COALESCE(b.status, 'ACTIVE'))) = 'ACTIVE' ";

    public ParkingslotJpaController(EntityManagerFactory emf) {
        super(emf, Parkingslot.class);
    }

    public void create(Parkingslot parkingslot) throws PreexistingEntityException, Exception {
        try {
            inTxVoid(em -> {
                if (parkingslot.getAreaId() != null && parkingslot.getAreaId().getAreaId() != null) {
                    parkingslot.setAreaId(em.getReference(Parkingarea.class, parkingslot.getAreaId().getAreaId()));
                }
                parkingslot.setStatus(normalizeSlotStatus(parkingslot.getStatus(), parkingslot.getIsActive()));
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
        String status = normalizeSlotStatus(parkingslot.getStatus(), parkingslot.getIsActive());
        nativeUpdate(
                "UPDATE parking_slot SET slot_code = ?, status = ?, area_id = ?, vehicle_type_id = ? "
                + "WHERE slot_id = ?",
                parkingslot.getSlotCode(),
                status,
                parkingslot.getAreaId() != null ? parkingslot.getAreaId().getAreaId() : null,
                parkingslot.getVehicleTypeId() != null ? parkingslot.getVehicleTypeId().getVehicleTypeId() : null,
                parkingslot.getSlotId());
        if (emf.getCache() != null) {
            emf.getCache().evict(Parkingslot.class);
        }
    }

    private static String normalizeSlotStatus(String rawStatus, Boolean isActive) {
        if (Boolean.FALSE.equals(isActive)) {
            return "DISABLED";
        }
        if (rawStatus == null || rawStatus.trim().isEmpty()) {
            return "EMPTY";
        }
        String norm = rawStatus.trim().toUpperCase(Locale.ROOT);
        if ("OCCUPIED".equals(norm) || "MAINTENANCE".equals(norm) || "DISABLED".equals(norm) || "EMPTY".equals(norm)) {
            return norm;
        }
        if ("AVAILABLE".equals(norm) || "ACTIVE".equals(norm) || "RESERVED".equals(norm)) {
            return "EMPTY";
        }
        if ("OUT OF SERVICE".equals(norm) || "OUT_OF_SERVICE".equals(norm)) {
            return "MAINTENANCE";
        }
        return "EMPTY";
    }

    public Map<Integer, Map<String, Object>> findUpcomingBookingsRadar(int hoursAhead) {
        Map<Integer, Map<String, Object>> radarMap = new HashMap<Integer, Map<String, Object>>();
        try {
            List<Object[]> rows = nativeRows(
                    "SELECT b.slot_id, b.booking_id, b.target_time, b.departure_time, "
                    + "COALESCE(c.name, 'Guest Customer') AS customer_name, "
                    + "COALESCE(v.license_plate, 'N/A') AS license_plate, "
                    + "COALESCE(vt.type_name, 'Standard') AS vehicle_type_name, "
                    + "ROUND(EXTRACT(EPOCH FROM (b.target_time - LOCALTIMESTAMP(0))) / 60.0)::int AS minutes_until_start "
                    + "FROM booking b "
                    + "JOIN customer c ON c.customer_id = b.customer_id "
                    + "JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                    + "LEFT JOIN ticket t ON t.booking_id = b.booking_id "
                    + "LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = v.vehicle_type_id "
                    + "WHERE b.slot_id IS NOT NULL "
                    + "  AND UPPER(BTRIM(b.status)) IN ('PENDING_PAYMENT', 'PENDING_APPROVAL', 'NEEDS_REVIEW', 'ACTIVE') "
                    + "  AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') >= LOCALTIMESTAMP(0) - INTERVAL '120 minutes' "
                    + "  AND b.target_time <= LOCALTIMESTAMP(0) + MAKE_INTERVAL(hours => ?) "
                    + "  AND NOT EXISTS (SELECT 1 FROM ticket tk WHERE tk.booking_id = b.booking_id AND tk.check_out_time IS NOT NULL) "
                    + "ORDER BY CASE WHEN b.target_time <= LOCALTIMESTAMP(0) THEN 0 ELSE 1 END ASC, b.target_time ASC",
                    hoursAhead);
            for (Object[] r : rows) {
                if (r[0] == null) {
                    continue;
                }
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
        if (slotId == null) {
            return null;
        }
        Object[] r = nativeSingleRow(
                "SELECT b.booking_id, COALESCE(b.status, t.status, s.status) AS booking_status, "
                + "COALESCE(t.entry_time, b.target_time, b.created_at) AS start_time, "
                + "COALESCE(b.departure_time, t.check_out_time, t.expected_check_out_at) AS end_time, "
                + "t.ticket_id, t.ticket_code, t.entry_time, t.status AS ticket_status, "
                + "COALESCE(b.customer_id, v.customer_id) AS customer_id, "
                + "COALESCE(c.name, 'Guest Customer') AS customer_name, "
                + "COALESCE(c.email, '') AS customer_email, "
                + "COALESCE(v.license_plate, 'N/A') AS license_plate, "
                + "COALESCE(vt.type_name, 'Standard') AS vehicle_type_name, "
                + "s.slot_code, s.status AS slot_status, "
                + "COALESCE(b.source_type, t.ticket_type, 'STANDARD') AS source_type, "
                + "COALESCE(lp.payment_method, 'Cash') AS payment_method, "
                + "CASE WHEN (t.ticket_id IS NOT NULL AND t.check_out_time IS NULL AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED', 'CHECKED_OUT')) THEN FALSE "
                + "  WHEN (b.booking_id IS NOT NULL AND UPPER(BTRIM(COALESCE(b.status, ''))) IN ('CHECKED_IN', 'ACTIVE', 'PENDING_APPROVAL', 'NEEDS_REVIEW', 'PENDING_PAYMENT') "
                + "    AND (b.departure_time IS NULL OR b.departure_time >= LOCALTIMESTAMP(0) - INTERVAL '15 minutes')) THEN FALSE "
                + "  ELSE TRUE END AS is_historical, "
                + "CASE WHEN mp.pass_id IS NOT NULL THEN TRUE ELSE FALSE END AS has_monthly_pass, "
                + "mp.pass_code AS monthly_pass_code, mpp.plan_name AS monthly_pass_plan "
                + "FROM parking_slot s "
                + "LEFT JOIN parking_area pa ON pa.area_id = s.area_id "
                + "LEFT JOIN booking b ON b.slot_id = s.slot_id "
                + "LEFT JOIN ticket t ON t.booking_id = b.booking_id "
                + "LEFT JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id) "
                + "LEFT JOIN customer c ON c.customer_id = COALESCE(b.customer_id, v.customer_id) "
                + "LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = COALESCE(v.vehicle_type_id, s.vehicle_type_id, pa.vehicle_type_id) "
                + "LEFT JOIN LATERAL ("
                + "  SELECT pm.method_name AS payment_method "
                + "  FROM payment p "
                + "  JOIN payment_method pm ON pm.payment_method_id = p.payment_method_id "
                + "  WHERE ((b.booking_id IS NOT NULL AND p.booking_id = b.booking_id) "
                + "     OR (t.ticket_id IS NOT NULL AND p.ticket_id = t.ticket_id)) "
                + "    AND p.transaction_type = 'CHARGE' "
                + "  ORDER BY p.payment_id DESC LIMIT 1"
                + ") lp ON TRUE "
                + "LEFT JOIN monthly_pass mp ON mp.status = 'ACTIVE' AND LOCALTIMESTAMP(0) BETWEEN mp.start_date AND mp.end_date "
                + "  AND ((v.vehicle_id IS NOT NULL AND mp.vehicle_id = v.vehicle_id) "
                + "    OR (COALESCE(b.customer_id, v.customer_id) IS NOT NULL AND mp.customer_id = COALESCE(b.customer_id, v.customer_id))) "
                + "LEFT JOIN monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                + "WHERE s.slot_id = ? "
                + "ORDER BY is_historical ASC, "
                + "  CASE WHEN (t.ticket_id IS NOT NULL AND t.check_out_time IS NULL AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED', 'CHECKED_OUT')) THEN 0 ELSE 1 END ASC, "
                + "  COALESCE(t.entry_time, b.target_time, b.created_at) DESC "
                + "LIMIT 1",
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
        if (row == null) {
            return new int[]{0, 0, 0};
        }
        return new int[]{toInt(row[0]), toInt(row[1]), toInt(row[2])};
    }

    public int[] getHorizonReservationCounts() {
        try {
            Object[] row = nativeSingleRow(
                    "SELECT "
                    + "COALESCE(SUM(CASE WHEN b.target_time <= LOCALTIMESTAMP(0) + INTERVAL '30 minutes' "
                    + "  AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') >= LOCALTIMESTAMP(0) - INTERVAL '15 minutes' THEN 1 ELSE 0 END), 0), "
                    + "COALESCE(SUM(CASE WHEN b.target_time > LOCALTIMESTAMP(0) + INTERVAL '30 minutes' "
                    + "  AND b.target_time <= LOCALTIMESTAMP(0) + INTERVAL '24 hours' THEN 1 ELSE 0 END), 0), "
                    + "COALESCE(SUM(CASE WHEN b.target_time > LOCALTIMESTAMP(0) + INTERVAL '24 hours' THEN 1 ELSE 0 END), 0) "
                    + "FROM booking b "
                    + "WHERE UPPER(BTRIM(b.status)) = 'ACTIVE' "
                    + "AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.booking_id = b.booking_id AND t.check_out_time IS NOT NULL)");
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
        String locationJoins = " LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = COALESCE(s.vehicle_type_id, a.vehicle_type_id) "
                + "LEFT JOIN floor f ON a.floor_id = f.floor_id "
                + "LEFT JOIN building b ON f.building_id = b.building_id ";
        String activeFilter = " WHERE " + ACTIVE_HIERARCHY_FILTER;
        String ownHoldExclusion = (ownHoldId != null && ownHoldToken != null)
                ? " AND NOT (h.slot_hold_id = ? AND h.hold_token = ?) " : " ";

        String sql = hasWindow
                ? "SELECT s.slot_id, s.slot_code, COALESCE(vt.type_name, 'Standard'), "
                + "CASE WHEN UPPER(BTRIM(s.status)) IN ('MAINTENANCE', 'DISABLED') THEN s.status "
                + "WHEN EXISTS (SELECT 1 FROM booking bk WHERE bk.slot_id = s.slot_id "
                + "AND UPPER(BTRIM(bk.status)) IN ('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW','PENDING_PAYMENT') "
                + "AND bk.target_time < ? "
                + "AND ? < COALESCE(bk.departure_time, bk.target_time + INTERVAL '2 hours')) THEN 'Reserved' "
                + "WHEN EXISTS (SELECT 1 FROM ticket t JOIN booking bk2 ON t.booking_id = bk2.booking_id "
                + "WHERE bk2.slot_id = s.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                + "AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED','CHECKED_OUT')) THEN 'Reserved' "
                + "WHEN EXISTS (SELECT 1 FROM slot_hold h WHERE h.slot_id = s.slot_id "
                + "AND UPPER(BTRIM(h.status)) = 'ACTIVE' AND h.hold_until > LOCALTIMESTAMP(0) "
                + "AND h.arrival_time < ? "
                + "AND ? < h.departure_time" + ownHoldExclusion + ") THEN 'Reserved' "
                + "ELSE 'Empty' END" + locationCols
                + "FROM parking_slot s JOIN parking_area a ON s.area_id = a.area_id"
                + locationJoins + activeFilter + "ORDER BY b.code, a.area_code, s.slot_code"
                : "SELECT s.slot_id, s.slot_code, COALESCE(vt.type_name, 'Standard'), s.status" + locationCols
                + "FROM parking_slot s JOIN parking_area a ON s.area_id = a.area_id"
                + locationJoins + activeFilter + "ORDER BY b.code, a.area_code, s.slot_code";

        List<Object> params = new ArrayList<Object>();
        if (hasWindow) {
            Date paddedStart = new Date(arrivalTime.getTime() - bufferMin * 60_000L);
            Date paddedEnd = new Date(departureTime.getTime() + bufferMin * 60_000L);
            params.add(paddedEnd);
            params.add(paddedStart);
            params.add(paddedEnd);
            params.add(paddedStart);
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
                + "COALESCE(f.name, f.floor_code, ''), COALESCE(b.name, ''), COALESCE(vt.type_name, 'Standard'), "
                + "COALESCE(b.building_id, 0), COALESCE(b.code, ''), COALESCE(f.floor_code, ''), "
                + "COALESCE(a.map_layout, 'STANDARD_CAR'), s.status "
                + "FROM parking_slot s JOIN parking_area a ON s.area_id = a.area_id "
                + "LEFT JOIN vehicle_type vt ON vt.vehicle_type_id = COALESCE(s.vehicle_type_id, a.vehicle_type_id) "
                + "LEFT JOIN floor f ON a.floor_id = f.floor_id "
                + "LEFT JOIN building b ON f.building_id = b.building_id "
                + "WHERE UPPER(BTRIM(s.status)) = 'EMPTY' AND " + ACTIVE_HIERARCHY_FILTER
                + "AND COALESCE(s.vehicle_type_id, a.vehicle_type_id) = ?1 "
                + "AND NOT EXISTS (SELECT 1 FROM booking bk WHERE bk.slot_id = s.slot_id "
                + "AND UPPER(BTRIM(bk.status)) IN ('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW','PENDING_PAYMENT') "
                + "AND bk.target_time < ?2 AND COALESCE(bk.departure_time, bk.target_time + INTERVAL '2 hours') > ?3) "
                + "AND NOT EXISTS (SELECT 1 FROM ticket t JOIN booking bk2 ON t.booking_id = bk2.booking_id "
                + "WHERE bk2.slot_id = s.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                + "AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED','CHECKED_OUT')) "
                + "AND NOT EXISTS (SELECT 1 FROM slot_hold sh WHERE sh.slot_id = s.slot_id "
                + "AND UPPER(BTRIM(sh.status)) = 'ACTIVE' AND sh.hold_until > LOCALTIMESTAMP(0) "
                + "AND sh.arrival_time < ?2 AND sh.departure_time > ?3) ");
        if (excludeSlotIds != null && !excludeSlotIds.isEmpty()) {
            sql.append("AND s.slot_id NOT IN (");
            for (int i = 0; i < excludeSlotIds.size(); i++) {
                if (i > 0) {
                    sql.append(',');
                }
                sql.append('?').append(4 + i);
            }
            sql.append(") ");
        }
        sql.append("ORDER BY a.area_code, s.slot_code");

        return withEm(em -> {
            Query query = em.createNativeQuery(sql.toString())
                    .setParameter(1, vehicleTypeId)
                    .setParameter(2, paddedEnd)
                    .setParameter(3, paddedStart)
                    .setMaxResults(limit);
            if (excludeSlotIds != null) {
                for (int i = 0; i < excludeSlotIds.size(); i++) {
                    query.setParameter(4 + i, excludeSlotIds.get(i));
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
                + "FROM parking_slot s JOIN parking_area a ON s.area_id = a.area_id "
                + "LEFT JOIN floor f ON a.floor_id = f.floor_id "
                + "LEFT JOIN building b ON f.building_id = b.building_id "
                + "WHERE UPPER(BTRIM(s.status)) = 'EMPTY' AND s.slot_id <> ?1 AND "
                + ACTIVE_HIERARCHY_FILTER
                + "AND (?2 = 0 OR a.floor_id = ?3) "
                + "AND COALESCE(s.vehicle_type_id, a.vehicle_type_id) = ?4 "
                + "AND NOT EXISTS (SELECT 1 FROM booking bk WHERE bk.slot_id = s.slot_id "
                + "AND UPPER(BTRIM(bk.status)) IN ('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW','PENDING_PAYMENT') "
                + "AND bk.target_time < ?5 AND COALESCE(bk.departure_time, bk.target_time + INTERVAL '2 hours') > ?6) "
                + "ORDER BY a.area_code, s.slot_code",
                currentSlotId, sameFloor ? 1 : 0, floorId, vehicleTypeId, windowEnd, windowStart);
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
