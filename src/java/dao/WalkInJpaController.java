package dao;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import lombok.AllArgsConstructor;
import lombok.Getter;
import utils.JpaFactory;
import utils.PasswordUtils;
import utils.QRUtils;
import utils.WalkInRequestValidator;

/**
 * Owns the atomic staff walk-in workflow. Booking, ticket, check-in, slot
 * occupancy, parking log, and audit records are committed together.
 */
public class WalkInJpaController extends BaseJpaDao<Object, Integer> {

    private static final String LIVE_BOOKING_STATUS =
            "LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review')";
    private static final String NORM_PLATE_EXPR =
            "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(%s)),'-',''),' ',''),'.',''))";

    public WalkInJpaController(EntityManagerFactory emf) {
        super(emf);
    }

    public List<SlotOption> findAvailableSlots(int vehicleTypeId) {
        List<Object[]> rows = nativeRows(
                "SELECT ps.slot_id, ps.slot_code, ps.slot_type, "
                + "CASE "
                + "WHEN LOWER(LTRIM(RTRIM(ps.status))) IN ('maintenance', 'out of service') THEN ps.status "
                + "WHEN EXISTS (SELECT 1 FROM dbo.Booking bk WHERE bk.slot_id = ps.slot_id "
                + "AND LOWER(LTRIM(RTRIM(bk.status))) IN ('active','occupied','pending-approval','needs-review') "
                + "AND bk.target_time < DATEADD(hour, 2, GETDATE()) "
                + "AND COALESCE(bk.departure_time, DATEADD(hour, 2, bk.target_time)) > GETDATE()) THEN 'Reserved' "
                + "WHEN EXISTS (SELECT 1 FROM dbo.Ticket t JOIN dbo.Booking bk2 ON t.booking_id = bk2.booking_id "
                + "WHERE bk2.slot_id = ps.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED')) THEN 'Reserved' "
                + "WHEN EXISTS (SELECT 1 FROM dbo.Slot_hold sh WHERE sh.slot_id = ps.slot_id "
                + "AND LOWER(LTRIM(RTRIM(sh.status))) = 'active' AND sh.hold_until > GETDATE()) THEN 'Reserved' "
                + "ELSE ps.status END AS map_status, "
                + "pa.area_id, pa.area_code, COALESCE(pa.map_layout, 'STANDARD_CAR'), "
                + "fl.floor_id, COALESCE(fl.name, fl.floor_code, ''), fl.floor_code, "
                + "b.building_id, COALESCE(b.code, ''), COALESCE(b.name, '') "
                + "FROM dbo.Parking_slot ps "
                + "JOIN dbo.Parking_area pa ON pa.area_id = ps.area_id "
                + "LEFT JOIN dbo.Floor fl ON pa.floor_id = fl.floor_id "
                + "LEFT JOIN dbo.Building b ON fl.building_id = b.building_id "
                + "JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = ? "
                + "WHERE LOWER(LTRIM(RTRIM(ps.slot_type))) = LOWER(LTRIM(RTRIM(vt.type_name))) "
                + "AND COALESCE(ps.is_active, 1) = 1 "
                + "AND LOWER(LTRIM(RTRIM(COALESCE(ps.status, '')))) <> 'removed' "
                + "AND COALESCE(pa.is_active, 1) = 1 "
                + "AND UPPER(LTRIM(RTRIM(COALESCE(pa.status, 'ACTIVE')))) = 'ACTIVE' "
                + "AND UPPER(LTRIM(RTRIM(COALESCE(fl.status, 'ACTIVE')))) = 'ACTIVE' "
                + "AND UPPER(LTRIM(RTRIM(COALESCE(b.status, 'ACTIVE')))) = 'ACTIVE' "
                + "ORDER BY b.code, pa.area_code, ps.slot_code",
                vehicleTypeId);
        List<SlotOption> options = new ArrayList<SlotOption>(rows.size());
        for (Object[] row : rows) {
            options.add(new SlotOption(idOrNeg(row[0]), toStr(row[1]), toStr(row[2]), toStr(row[5]),
                    toStr(row[3]), idOrNeg(row[4]), toStr(row[6]), idOrNeg(row[7]), toStr(row[8]),
                    toStr(row[9]), idOrNeg(row[10]), toStr(row[11]), toStr(row[12])));
        }
        return options;
    }

    public List<QrCardOption> findAvailableQrCards() {
        List<Object[]> rows = nativeRows(
                "SELECT card_code, qr_token FROM dbo.QR_card "
                + "WHERE UPPER(LTRIM(RTRIM(status))) = 'AVAILABLE' AND active_ticket_id IS NULL "
                + "ORDER BY card_code");
        List<QrCardOption> options = new ArrayList<QrCardOption>(rows.size());
        for (Object[] row : rows) {
            String cardCode = toStr(row[0]);
            options.add(new QrCardOption(cardCode, QRUtils.buildWalkInCardText(cardCode, toStr(row[1]))));
        }
        return options;
    }

    public WalkInResult createAndCheckIn(String customerName, String email, String licensePlate,
            int vehicleTypeId, int slotId, int staffId, String idempotencyKey, String qrCardText) {
        String normalizedName = WalkInRequestValidator.normalizeCustomerName(customerName);
        String normalizedEmail = WalkInRequestValidator.normalizeEmail(email);
        String normalizedPlate = WalkInRequestValidator.normalizeLicensePlate(licensePlate);
        String normalizedKey = idempotencyKey.trim();
        boolean usePhysicalCard = qrCardText != null && !qrCardText.trim().isEmpty();
        QRUtils.ParsedWalkInCard parsedCard = null;
        if (usePhysicalCard) {
            parsedCard = QRUtils.parseWalkInCard(qrCardText);
            if (parsedCard == null) {
                throw new WalkInException(400, "QR_CARD_INVALID",
                        "Scan a valid fixed walk-in QR card before creating the ticket.");
            }
        }
        final QRUtils.ParsedWalkInCard cardToUse = parsedCard;

        return inTx(em -> {
            Object[] existing = nativeSingleRow(em,
                    "SELECT booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, created_by_staff_id "
                    + "FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE idempotency_key = ?",
                    normalizedKey);
            if (existing != null) {
                if (idOrNeg(existing[6]) != staffId
                        || !normalizedName.equals(toStr(existing[1]))
                        || !normalizedEmail.equals(WalkInRequestValidator.normalizeEmail(toStr(existing[2])))
                        || !WalkInRequestValidator.plateKey(normalizedPlate)
                                .equals(WalkInRequestValidator.plateKey(toStr(existing[3])))
                        || idOrNeg(existing[4]) != vehicleTypeId
                        || idOrNeg(existing[5]) != slotId) {
                    em.getTransaction().rollback();
                    throw new WalkInException(409, "IDEMPOTENCY_KEY_REUSED",
                            "This Idempotency-Key was already used for a different walk-in request.");
                }
                WalkInResult replay = loadResult(em, idOrNeg(existing[0]), true);
                if (replay == null) {
                    em.getTransaction().rollback();
                    throw new WalkInException(409, "INCOMPLETE_RETRY",
                            "The earlier walk-in request is incomplete and requires staff review.");
                }
                return replay;
            }

            Object[] blacklistMatches = nativeSingleRow(em,
                    "SELECT "
                    + "CASE WHEN EXISTS (SELECT 1 FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE email_normalized = ?) THEN 1 ELSE 0 END, "
                    + "CASE WHEN EXISTS (SELECT 1 FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE license_plate_normalized = ?) THEN 1 ELSE 0 END, "
                    + "CASE WHEN EXISTS (SELECT 1 FROM dbo.Customer c WHERE LOWER(LTRIM(RTRIM(c.email))) = ? AND ("
                    + "EXISTS (SELECT 1 FROM dbo.Blacklist b WITH (UPDLOCK, HOLDLOCK) WHERE b.email_normalized = LOWER(NULLIF(LTRIM(RTRIM(c.email)), ''))) "
                    + "OR EXISTS (SELECT 1 FROM dbo.Vehicle v JOIN dbo.Blacklist b WITH (UPDLOCK, HOLDLOCK) ON b.license_plate_normalized = "
                    + String.format(NORM_PLATE_EXPR, "v.license_plate") + " WHERE v.customer_id = c.customer_id) "
                    + "OR EXISTS (SELECT 1 FROM dbo.Monthly_pass mp JOIN dbo.Blacklist b WITH (UPDLOCK, HOLDLOCK) ON b.license_plate_normalized = "
                    + String.format(NORM_PLATE_EXPR, "mp.license_plate") + " WHERE mp.customer_id = c.customer_id))) THEN 1 ELSE 0 END",
                    normalizedEmail, WalkInRequestValidator.plateKey(normalizedPlate), normalizedEmail);
            boolean emailBl = blacklistMatches != null && idOrNeg(blacklistMatches[0]) > 0;
            boolean plateBl = blacklistMatches != null && idOrNeg(blacklistMatches[1]) > 0;
            boolean accountBl = blacklistMatches != null && idOrNeg(blacklistMatches[2]) > 0;
            if (emailBl || plateBl || accountBl) {
                em.getTransaction().rollback();
                throw new WalkInException(403, "BLACKLISTED_CUSTOMER",
                        accountBl && !emailBl && !plateBl
                                ? "This customer account contains a blacklisted email address or license plate"
                                : emailBl && plateBl ? "Mail and license plate are blacklisted"
                                : emailBl ? "Mail is blacklisted" : "License plate is blacklisted");
            }

            if (nativeScalar(em, "SELECT type_name FROM dbo.Vehicle_type WHERE vehicle_type_id = ?", vehicleTypeId) == null) {
                em.getTransaction().rollback();
                throw new WalkInException(400, "INVALID_VEHICLE_TYPE", "The selected vehicle type does not exist.");
            }

            Object[] slotRow = nativeSingleRow(em,
                    "SELECT ps.slot_id, ps.slot_code, ps.slot_type, vt.type_name "
                    + "FROM dbo.Parking_slot ps WITH (UPDLOCK, HOLDLOCK, ROWLOCK) "
                    + "JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = ? "
                    + "WHERE ps.slot_id = ? AND LOWER(LTRIM(RTRIM(ps.status))) = 'empty' "
                    + "AND LOWER(LTRIM(RTRIM(ps.slot_type))) = LOWER(LTRIM(RTRIM(vt.type_name))) "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking b WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE b.slot_id = ps.slot_id AND " + LIVE_BOOKING_STATUS
                    + " AND b.target_time < DATEADD(hour, 2, GETDATE()) "
                    + "AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > GETDATE())",
                    vehicleTypeId, slotId);
            if (slotRow == null) {
                em.getTransaction().rollback();
                throw new WalkInException(409, "SLOT_UNAVAILABLE",
                        "The selected slot is no longer available or does not fit this vehicle type.");
            }

            long plateConflicts = toLong(nativeScalar(em,
                    "SELECT COUNT(1) FROM dbo.Booking b WITH (UPDLOCK, HOLDLOCK) WHERE "
                    + String.format(NORM_PLATE_EXPR, "b.license_plate") + " = " + String.format(NORM_PLATE_EXPR, "?")
                    + " AND " + LIVE_BOOKING_STATUS,
                    normalizedPlate));
            if (plateConflicts > 0L) {
                em.getTransaction().rollback();
                throw new WalkInException(409, "VEHICLE_ALREADY_ACTIVE",
                        "This vehicle already has an active or occupied booking.");
            }

            QrCardAssignment card = usePhysicalCard ? lockAvailableQrCard(em, cardToUse) : null;
            int customerId = findOrCreateCustomer(em, normalizedName, normalizedEmail,
                    customerName != null && !customerName.trim().isEmpty());
            int vehicleId = findOrUpdateVehicle(em, customerId, vehicleTypeId, normalizedPlate);

            Integer activePassId = toNullableInt(nativeScalar(em,
                    "SELECT TOP 1 mp.pass_id FROM dbo.Monthly_pass mp "
                    + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                    + "JOIN dbo.Parking_slot ps ON ps.slot_id = ? "
                    + "WHERE " + String.format(NORM_PLATE_EXPR, "mp.license_plate") + " = " + String.format(NORM_PLATE_EXPR, "?")
                    + " AND mp.status = 'ACTIVE' AND mp.end_date >= GETDATE() "
                    + "AND (mpp.area_id IS NULL OR mpp.area_id = ps.area_id) ORDER BY mp.end_date DESC",
                    slotId, normalizedPlate));

            int bookingId = idOrNeg(nativeScalar(em,
                    "INSERT INTO dbo.Booking (customer_name, customer_email, license_plate, "
                    + "vehicle_type_id, slot_id, target_time, departure_time, created_at, status, payment_method, "
                    + "source_type, created_by_staff_id, idempotency_key, customer_id) "
                    + "OUTPUT INSERTED.booking_id VALUES (?, ?, ?, ?, ?, GETDATE(), NULL, "
                    + "GETDATE(), 'occupied', ?, 'WALK_IN', ?, ?, ?)",
                    normalizedName, normalizedEmail, normalizedPlate, vehicleTypeId, slotId,
                    activePassId != null ? "MonthlyPass" : "Cash",
                    staffId, normalizedKey, customerId > 0 ? Integer.valueOf(customerId) : null));

            String ticketCode = QRUtils.generateTicketCode();
            String claimToken = QRUtils.generateToken();
            String qrToken = QRUtils.deriveToken(ticketCode);
            int ticketId = idOrNeg(nativeScalar(em,
                    "INSERT INTO dbo.Ticket (booking_id, vehicle_id, check_in_by, entry_time, license_plate_snapshot, "
                    + "qr_code, status, note, ticket_type, monthly_pass_id, ticket_code, guest_claim_token) OUTPUT INSERTED.ticket_id "
                    + "VALUES (?, ?, ?, GETDATE(), ?, ?, 'CHECKED_IN', ?, ?, ?, ?, ?)",
                    bookingId, vehicleId, staffId, normalizedPlate, qrToken,
                    activePassId != null ? "SOURCE=WALK_IN_MONTHLY_PASS" : "SOURCE=WALK_IN",
                    activePassId != null ? "MONTHLY_PASS" : "WALK_IN",
                    activePassId, ticketCode, claimToken));
            nativeUpdate(em, "UPDATE dbo.Ticket SET qr_code = ? WHERE ticket_id = ?",
                    QRUtils.buildQrText(ticketId, qrToken), ticketId);

            insertPriceSnapshot(em, vehicleTypeId, ticketId, activePassId);
            if (usePhysicalCard) {
                assignQrCard(em, card, ticketId, staffId);
            }

            if (nativeUpdate(em, "UPDATE dbo.Parking_slot SET status = 'Occupied' WHERE slot_id = ? "
                    + "AND LOWER(LTRIM(RTRIM(status))) = 'empty'", slotId) != 1) {
                em.getTransaction().rollback();
                throw new WalkInException(409, "SLOT_UNAVAILABLE", "The selected slot was taken by another request.");
            }

            nativeUpdate(em,
                    "INSERT INTO dbo.Parking_log (ticket_id, staff_id, action, action_time, note) "
                    + "VALUES (?, ?, 'CHECK_IN', GETDATE(), 'Walk-in check-in')",
                    ticketId, staffId);
            recordAudit(em, staffId, "WALK_IN_CREATED", "Booking", bookingId,
                    "source=WALK_IN; ticket_id=" + ticketId + "; slot_id=" + slotId);
            recordAudit(em, staffId, "WALK_IN_TICKET_ISSUED", "Ticket", ticketId,
                    "booking_id=" + bookingId + "; vehicle_id=" + vehicleId);
            if (usePhysicalCard) {
                recordAudit(em, staffId, "WALK_IN_QR_CARD_ASSIGNED", "QR_card", card.getCardId(),
                        "card_code=" + card.getCardCode() + "; ticket_id=" + ticketId);
            }
            recordAudit(em, staffId, "WALK_IN_CHECK_IN", "ParkingSlot", slotId,
                    "booking_id=" + bookingId + "; ticket_id=" + ticketId + "; status=Occupied");

            WalkInResult result = loadResult(em, bookingId, false);
            if (result == null) {
                em.getTransaction().rollback();
                throw new WalkInException(500, "WALK_IN_RESULT_MISSING",
                        "The completed walk-in could not be verified.");
            }
            return result;
        });
    }

    private void insertPriceSnapshot(EntityManager em, int vehicleTypeId, int ticketId, Integer activePassId) {
        try {
            int methodId = activePassId != null ? 3 : 1;
            String pStatus = activePassId != null ? "Verified" : "Pending";
            String sourceName = activePassId != null ? "MONTHLY_PASS" : "WALK_IN";
            PricingrulesJpaController pricingDao = JpaFactory.get(PricingrulesJpaController.class);
            if (pricingDao == null) {
                return;
            }
            PricingrulesJpaController.FeeBreakdown fee = pricingDao.calculateFee(
                    vehicleTypeId, new Date(), new Date(System.currentTimeMillis() + 3600_000L),
                    null, JpaFactory.get(SystemConfigJpaController.class));
            if (fee != null) {
                nativeUpdate(em,
                        "INSERT INTO dbo.Payment (ticket_id,payment_method_id,amount,discount,final_amount,status,note,"
                        + "revenue_source,pricing_rule_id,rate_revision,snapshot_first_hour_price,snapshot_next_hour_price,"
                        + "snapshot_max_daily_price,snapshot_rounding_minutes,price_snapshot_at,base_fee,extra_hours_fee,"
                        + "peak_surcharge,overdue_fee,billed_hours) VALUES (?,?,?,?,?,?,N'Walk-in price snapshot created',"
                        + "?,?,?,?,?,?,?,GETDATE(),?,?,?,?,?)",
                        ticketId, methodId, fee.finalAmount.add(fee.discount), fee.discount,
                        activePassId != null ? BigDecimal.ZERO : fee.finalAmount, pStatus, sourceName,
                        fee.pricingRuleId, fee.rateRevision, fee.snapshotFirstHourPrice, fee.snapshotNextHourPrice,
                        fee.snapshotMaxDailyPrice, fee.snapshotRoundingMinutes, fee.baseFee, fee.extraHoursFee,
                        fee.peakSurcharge, fee.overdueFee, fee.billedHours);
            }
        } catch (Exception ignored) {
        }
    }

    private QrCardAssignment lockAvailableQrCard(EntityManager em, QRUtils.ParsedWalkInCard parsedCard) {
        Object[] row = nativeSingleRow(em,
                "SELECT card_id, card_code, status, active_ticket_id FROM dbo.QR_card WITH (UPDLOCK, HOLDLOCK, ROWLOCK) "
                + "WHERE UPPER(LTRIM(RTRIM(card_code))) = ? AND qr_token = ?",
                parsedCard.getCardCode(), parsedCard.getToken());
        if (row == null) {
            throw new WalkInException(400, "QR_CARD_INVALID",
                    "This fixed QR card is not recognized. Use a registered walk-in card.");
        }
        String status = toStr(row[2]).trim();
        if ("LOST".equalsIgnoreCase(status) || "DISABLED".equalsIgnoreCase(status)) {
            throw new WalkInException(409, "QR_CARD_UNAVAILABLE",
                    "This fixed QR card is unavailable. Use another registered card.");
        }
        if (!"AVAILABLE".equalsIgnoreCase(status) || row[3] != null) {
            throw new WalkInException(409, "QR_CARD_IN_USE",
                    "This fixed QR card is already assigned to another active vehicle.");
        }
        return new QrCardAssignment(idOrNeg(row[0]), toStr(row[1]));
    }

    private void assignQrCard(EntityManager em, QrCardAssignment card, int ticketId, int staffId) {
        if (nativeUpdate(em,
                "UPDATE dbo.QR_card SET status = 'IN_USE', active_ticket_id = ?, updated_at = SYSDATETIME() "
                + "WHERE card_id = ? AND status = 'AVAILABLE' AND active_ticket_id IS NULL",
                ticketId, card.getCardId()) != 1) {
            throw new WalkInException(409, "QR_CARD_IN_USE",
                    "This fixed QR card was just assigned to another vehicle. Scan a different card.");
        }
        nativeUpdate(em,
                "INSERT INTO dbo.QR_card_session (card_id, ticket_id, assigned_by_staff_id, assigned_at, status) "
                + "VALUES (?, ?, ?, SYSDATETIME(), 'ACTIVE')",
                card.getCardId(), ticketId, staffId);
    }

    private int findOrCreateCustomer(EntityManager em, String name, String email, boolean updateName) {
        if (email == null || email.trim().isEmpty()) {
            return -1;
        }
        Integer existingId = toNullableInt(nativeScalar(em,
                "SELECT TOP 1 customer_id FROM dbo.Customer WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE LOWER(email) = LOWER(?) ORDER BY customer_id", email));
        if (existingId != null) {
            if (updateName) {
                nativeUpdate(em, "UPDATE dbo.Customer SET name = ? WHERE customer_id = ?", name, existingId);
            }
            return existingId.intValue();
        }
        String placeholderHash = PasswordUtils.hash(UUID.randomUUID().toString());
        return idOrNeg(nativeScalar(em,
                "INSERT INTO dbo.Customer (name, email, password_hash, address, created_at) "
                + "OUTPUT INSERTED.customer_id VALUES (?, ?, ?, NULL, GETDATE())",
                name, email, placeholderHash));
    }

    private int findOrUpdateVehicle(EntityManager em, int customerId, int vehicleTypeId, String plate) {
        Integer vehicleId = toNullableInt(nativeScalar(em,
                "SELECT vehicle_id FROM dbo.Vehicle WITH (UPDLOCK, HOLDLOCK) WHERE "
                + String.format(NORM_PLATE_EXPR, "license_plate") + " = " + String.format(NORM_PLATE_EXPR, "?"),
                plate));
        if (vehicleId != null) {
            if (customerId > 0) {
                nativeUpdate(em, "UPDATE dbo.Vehicle SET customer_id = ?, vehicle_type_id = ?, license_plate = ? WHERE vehicle_id = ?",
                        customerId, vehicleTypeId, plate, vehicleId);
            } else {
                nativeUpdate(em, "UPDATE dbo.Vehicle SET vehicle_type_id = ?, license_plate = ? WHERE vehicle_id = ?",
                        vehicleTypeId, plate, vehicleId);
            }
            return vehicleId.intValue();
        }
        return idOrNeg(nativeScalar(em,
                "INSERT INTO dbo.Vehicle (customer_id, vehicle_type_id, license_plate, created_at) "
                + "OUTPUT INSERTED.vehicle_id VALUES (?, ?, ?, GETDATE())",
                customerId > 0 ? Integer.valueOf(customerId) : null, vehicleTypeId, plate));
    }

    private void recordAudit(EntityManager em, int staffId, String action, String targetType,
            int targetId, String detail) {
        nativeUpdate(em,
                "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                + "VALUES (?, ?, ?, ?, ?, SYSDATETIME())",
                staffId, action, targetType, String.valueOf(targetId), detail);
    }

    private WalkInResult loadResult(EntityManager em, int bookingId, boolean replayed) {
        Object[] row = nativeSingleRow(em,
                "SELECT b.booking_id, t.ticket_id, t.qr_code, s.slot_code, b.license_plate, vt.type_name, "
                + "b.customer_name, b.customer_email, t.entry_time, qc.card_code, qc.qr_token "
                + "FROM dbo.Booking b JOIN dbo.Ticket t ON t.booking_id = b.booking_id "
                + "JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                + "JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = b.vehicle_type_id "
                + "LEFT JOIN dbo.QR_card qc ON qc.active_ticket_id = t.ticket_id "
                + "WHERE b.booking_id = ? AND b.source_type = 'WALK_IN'", bookingId);
        if (row == null) {
            return null;
        }
        String cardCode = toStr(row[9]);
        return new WalkInResult(idOrNeg(row[0]), idOrNeg(row[1]), toStr(row[2]), toStr(row[3]),
                toStr(row[4]), toStr(row[5]), toStr(row[6]), toStr(row[7]), toStr(row[8]),
                cardCode, cardCode.isEmpty() ? "" : QRUtils.buildWalkInCardText(cardCode, toStr(row[10])), replayed);
    }

    private static int idOrNeg(Object value) {
        return value == null ? -1 : toInt(value);
    }

    @Getter @AllArgsConstructor
    public static final class SlotOption {
        private final int slotId;
        private final String slotCode;
        private final String slotType;
        private final String areaCode;
        private final String status;
        private final int areaId;
        private final String mapLayout;
        private final int floorId;
        private final String floorName;
        private final String floorCode;
        private final int buildingId;
        private final String buildingCode;
        private final String buildingName;
    }

    @Getter @AllArgsConstructor
    public static final class QrCardOption {
        private final String cardCode;
        private final String qrCardText;
    }

    @Getter @AllArgsConstructor
    private static final class QrCardAssignment {
        private final int cardId;
        private final String cardCode;
    }

    @Getter @AllArgsConstructor
    public static final class WalkInResult {
        private final int bookingId;
        private final int ticketId;
        private final String qrText;
        private final String slotCode;
        private final String licensePlate;
        private final String vehicleType;
        private final String customerName;
        private final String customerEmail;
        private final String entryTime;
        private final String qrCardCode;
        private final String qrCardText;
        private final boolean replayed;
    }

    @Getter
    public static final class WalkInException extends RuntimeException {
        private final int httpStatus;
        private final String code;

        public WalkInException(int httpStatus, String code, String message) {
            super(message);
            this.httpStatus = httpStatus;
            this.code = code;
        }
    }
}
