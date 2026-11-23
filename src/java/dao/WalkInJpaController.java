package dao;

import constants.SQLCommands;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import lombok.AllArgsConstructor;
import lombok.Getter;
import utils.JpaFactory;
import utils.QRUtils;
import utils.WalkInRequestValidator;

/**
 * Owns the atomic staff walk-in workflow. Booking, ticket, check-in, slot
 * occupancy, parking log, and audit records are committed together.
 */
public class WalkInJpaController extends BaseJpaDao<Object, Integer> {

    private static final String LIVE_BOOKING_STATUS =
            "UPPER(BTRIM(b.status)) IN ('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW','PENDING_PAYMENT')";
    private static final String NORM_PLATE_EXPR =
            "UPPER(REPLACE(REPLACE(REPLACE(BTRIM(%s),'-',''),' ',''),'.',''))";

    public WalkInJpaController(EntityManagerFactory emf) {
        super(emf);
    }

    public List<SlotOption> findAvailableSlots(int vehicleTypeId) {
        List<Object[]> rows = nativeRows(
                "SELECT ps.slot_id, ps.slot_code, COALESCE(eff_vt.type_name, vt.type_name), "
                + "CASE "
                + "WHEN UPPER(BTRIM(ps.status)) IN ('MAINTENANCE', 'DISABLED') THEN ps.status "
                + "WHEN EXISTS (SELECT 1 FROM booking bk WHERE bk.slot_id = ps.slot_id "
                + "  AND UPPER(BTRIM(bk.status)) IN ('ACTIVE','CHECKED_IN','PENDING_APPROVAL','NEEDS_REVIEW','PENDING_PAYMENT') "
                + "  AND bk.target_time < LOCALTIMESTAMP(0) + INTERVAL '2 hours' "
                + "  AND COALESCE(bk.departure_time, bk.target_time + INTERVAL '2 hours') > LOCALTIMESTAMP(0)) THEN 'Reserved' "
                + "WHEN EXISTS (SELECT 1 FROM ticket t JOIN booking bk2 ON t.booking_id = bk2.booking_id "
                + "  WHERE bk2.slot_id = ps.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                + "  AND UPPER(BTRIM(COALESCE(t.status, ''))) NOT IN ('CANCELLED','CHECKED_OUT','LOST_CARD')) THEN 'Reserved' "
                + "WHEN EXISTS (SELECT 1 FROM slot_hold sh WHERE sh.slot_id = ps.slot_id "
                + "  AND UPPER(BTRIM(sh.status)) = 'ACTIVE' AND sh.hold_until > LOCALTIMESTAMP(0)) THEN 'Reserved' "
                + "ELSE ps.status END AS map_status, "
                + "pa.area_id, pa.area_code, COALESCE(pa.map_layout, 'STANDARD_CAR'), "
                + "fl.floor_id, COALESCE(fl.name, fl.floor_code, ''), fl.floor_code, "
                + "b.building_id, COALESCE(b.code, ''), COALESCE(b.name, '') "
                + "FROM parking_slot ps "
                + "JOIN parking_area pa ON pa.area_id = ps.area_id "
                + "LEFT JOIN floor fl ON pa.floor_id = fl.floor_id "
                + "LEFT JOIN building b ON fl.building_id = b.building_id "
                + "JOIN vehicle_type vt ON vt.vehicle_type_id = ? "
                + "LEFT JOIN vehicle_type eff_vt ON eff_vt.vehicle_type_id = COALESCE(ps.vehicle_type_id, pa.vehicle_type_id) "
                + "WHERE COALESCE(ps.vehicle_type_id, pa.vehicle_type_id) = ? "
                + "AND UPPER(BTRIM(COALESCE(ps.status, ''))) <> 'DISABLED' "
                + "AND UPPER(BTRIM(COALESCE(pa.status, 'ACTIVE'))) = 'ACTIVE' "
                + "AND UPPER(BTRIM(COALESCE(fl.status, 'ACTIVE'))) = 'ACTIVE' "
                + "AND UPPER(BTRIM(COALESCE(b.status, 'ACTIVE'))) = 'ACTIVE' "
                + "ORDER BY b.code, pa.area_code, ps.slot_code",
                vehicleTypeId, vehicleTypeId);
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
                "SELECT qc.card_code, qc.qr_token FROM qr_card qc "
                + "WHERE UPPER(BTRIM(qc.status)) = 'AVAILABLE' "
                + "AND NOT EXISTS (SELECT 1 FROM qr_card_session qcs "
                + "  WHERE qcs.card_id = qc.card_id AND UPPER(BTRIM(qcs.status)) = 'ACTIVE') "
                + "ORDER BY qc.card_code");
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
                    "SELECT b.booking_id, COALESCE(c.name, ''), COALESCE(c.email, ''), v.license_plate, "
                    + "v.vehicle_type_id, b.slot_id, b.created_by_staff_id "
                    + "FROM booking b "
                    + "JOIN customer c ON c.customer_id = b.customer_id "
                    + "JOIN vehicle v ON v.vehicle_id = b.vehicle_id "
                    + "WHERE b.idempotency_key = ? FOR UPDATE OF b",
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

            String plateKey = WalkInRequestValidator.plateKey(normalizedPlate);
            Object[] blacklistMatches = nativeSingleRow(em,
                    "SELECT "
                    + "CASE WHEN NULLIF(CAST(? AS varchar), '') IS NOT NULL AND EXISTS ("
                    + "  SELECT 1 FROM blacklist_entry be WHERE UPPER(BTRIM(be.status)) = 'ACTIVE' AND ("
                    + "    LOWER(BTRIM(COALESCE(be.subject_email, ''))) = LOWER(BTRIM(CAST(? AS varchar))) "
                    + "    OR EXISTS (SELECT 1 FROM customer c WHERE c.customer_id = be.customer_id "
                    + "      AND LOWER(BTRIM(COALESCE(c.email, ''))) = LOWER(BTRIM(CAST(? AS varchar))))"
                    + "  )) THEN 1 ELSE 0 END, "
                    + "CASE WHEN EXISTS ("
                    + "  SELECT 1 FROM blacklist_entry be WHERE UPPER(BTRIM(be.status)) = 'ACTIVE' AND ("
                    + "    (be.subject_plate IS NOT NULL AND " + String.format(NORM_PLATE_EXPR, "be.subject_plate") + " = CAST(? AS varchar)) "
                    + "    OR EXISTS (SELECT 1 FROM vehicle v WHERE v.vehicle_id = be.vehicle_id AND "
                    + "      " + String.format(NORM_PLATE_EXPR, "v.license_plate") + " = CAST(? AS varchar))"
                    + "  )) THEN 1 ELSE 0 END, "
                    + "CASE WHEN NULLIF(CAST(? AS varchar), '') IS NOT NULL AND EXISTS ("
                    + "  SELECT 1 FROM customer c WHERE LOWER(BTRIM(COALESCE(c.email, ''))) = LOWER(BTRIM(CAST(? AS varchar))) AND ("
                    + "    EXISTS (SELECT 1 FROM blacklist_entry be WHERE UPPER(BTRIM(be.status)) = 'ACTIVE' "
                    + "      AND (be.customer_id = c.customer_id OR LOWER(BTRIM(COALESCE(be.subject_email, ''))) = LOWER(NULLIF(BTRIM(c.email), '')))) "
                    + "    OR EXISTS (SELECT 1 FROM vehicle v JOIN blacklist_entry be ON UPPER(BTRIM(be.status)) = 'ACTIVE' "
                    + "      AND (be.vehicle_id = v.vehicle_id OR (be.subject_plate IS NOT NULL AND "
                    + "        " + String.format(NORM_PLATE_EXPR, "be.subject_plate") + " = " + String.format(NORM_PLATE_EXPR, "v.license_plate") + ")) "
                    + "      WHERE v.customer_id = c.customer_id) "
                    + "    OR EXISTS (SELECT 1 FROM monthly_pass mp JOIN vehicle mv ON mv.vehicle_id = mp.vehicle_id "
                    + "      JOIN blacklist_entry be ON UPPER(BTRIM(be.status)) = 'ACTIVE' "
                    + "      AND (be.vehicle_id = mv.vehicle_id OR (be.subject_plate IS NOT NULL AND "
                    + "        " + String.format(NORM_PLATE_EXPR, "be.subject_plate") + " = " + String.format(NORM_PLATE_EXPR, "mv.license_plate") + ")) "
                    + "      WHERE mp.customer_id = c.customer_id)"
                    + ")) THEN 1 ELSE 0 END",
                    normalizedEmail, normalizedEmail, normalizedEmail,
                    plateKey, plateKey,
                    normalizedEmail, normalizedEmail);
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

            if (nativeScalar(em, "SELECT type_name FROM vehicle_type WHERE vehicle_type_id = ?", vehicleTypeId) == null) {
                em.getTransaction().rollback();
                throw new WalkInException(400, "INVALID_VEHICLE_TYPE", "The selected vehicle type does not exist.");
            }

            Object[] slotRow = nativeSingleRow(em,
                    "SELECT ps.slot_id, ps.slot_code, vt.type_name "
                    + "FROM parking_slot ps "
                    + "JOIN parking_area pa ON pa.area_id = ps.area_id "
                    + "LEFT JOIN floor fl ON pa.floor_id = fl.floor_id "
                    + "LEFT JOIN building bd ON fl.building_id = bd.building_id "
                    + "JOIN vehicle_type vt ON vt.vehicle_type_id = ? "
                    + "WHERE ps.slot_id = ? AND UPPER(BTRIM(ps.status)) = 'EMPTY' "
                    + "AND COALESCE(ps.vehicle_type_id, pa.vehicle_type_id) = ? "
                    + "AND UPPER(BTRIM(COALESCE(pa.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "AND UPPER(BTRIM(COALESCE(fl.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "AND UPPER(BTRIM(COALESCE(bd.status, 'ACTIVE'))) = 'ACTIVE' "
                    + "AND NOT EXISTS (SELECT 1 FROM booking b "
                    + "  WHERE b.slot_id = ps.slot_id AND " + LIVE_BOOKING_STATUS
                    + "  AND b.target_time < LOCALTIMESTAMP(0) + INTERVAL '2 hours' "
                    + "  AND COALESCE(b.departure_time, b.target_time + INTERVAL '2 hours') > LOCALTIMESTAMP(0)) "
                    + "FOR UPDATE OF ps",
                    vehicleTypeId, slotId, vehicleTypeId);
            if (slotRow == null) {
                em.getTransaction().rollback();
                throw new WalkInException(409, "SLOT_UNAVAILABLE",
                        "The selected slot is no longer available or does not fit this vehicle type.");
            }

            long plateConflicts = toLong(nativeScalar(em,
                    "SELECT COUNT(*) FROM booking b JOIN vehicle v ON v.vehicle_id = b.vehicle_id WHERE "
                    + String.format(NORM_PLATE_EXPR, "v.license_plate") + " = " + String.format(NORM_PLATE_EXPR, "CAST(? AS varchar)")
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
                    "SELECT mp.pass_id FROM monthly_pass mp "
                    + "JOIN monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                    + "JOIN vehicle mv ON mv.vehicle_id = mp.vehicle_id "
                    + "JOIN parking_slot ps ON ps.slot_id = ? "
                    + "WHERE " + String.format(NORM_PLATE_EXPR, "mv.license_plate") + " = " + String.format(NORM_PLATE_EXPR, "CAST(? AS varchar)")
                    + " AND mp.status = 'ACTIVE' AND mp.end_date >= CURRENT_DATE "
                    + "AND (mpp.area_id IS NULL OR mpp.area_id = ps.area_id) "
                    + "ORDER BY mp.end_date DESC LIMIT 1",
                    slotId, normalizedPlate));

            int bookingId = idOrNeg(nativeScalar(em,
                    "INSERT INTO booking (customer_id, vehicle_id, slot_id, source_type, created_by_staff_id, "
                    + "idempotency_key, target_time, departure_time, status, created_at) "
                    + "VALUES (?, ?, ?, 'WALK_IN', ?, ?, LOCALTIMESTAMP(0), NULL, 'CHECKED_IN', LOCALTIMESTAMP(0)) "
                    + "RETURNING booking_id",
                    customerId, vehicleId, slotId, staffId, normalizedKey));

            String ticketCode = QRUtils.generateTicketCode();
            String claimToken = QRUtils.generateToken();
            String qrToken = QRUtils.deriveToken(ticketCode);
            int ticketId = idOrNeg(nativeScalar(em,
                    "INSERT INTO ticket (booking_id, vehicle_id, check_in_by_staff_id, entry_time, "
                    + "qr_code, status, note, ticket_type, monthly_pass_id, ticket_code, guest_claim_token) "
                    + "VALUES (?, ?, ?, LOCALTIMESTAMP(0), ?, 'CHECKED_IN', ?, ?, ?, ?, ?) "
                    + "RETURNING ticket_id",
                    bookingId, vehicleId, staffId, qrToken,
                    activePassId != null ? "SOURCE=WALK_IN_MONTHLY_PASS" : "SOURCE=WALK_IN",
                    activePassId != null ? "MONTHLY_PASS" : "WALK_IN",
                    activePassId, ticketCode, claimToken));
            nativeUpdate(em, "UPDATE ticket SET qr_code = ? WHERE ticket_id = ?",
                    QRUtils.buildQrText(ticketId, qrToken), ticketId);

            insertPriceSnapshot(em, vehicleTypeId, ticketId, activePassId);
            if (usePhysicalCard) {
                assignQrCard(em, card, ticketId, staffId);
            }

            if (nativeUpdate(em, "UPDATE parking_slot SET status = 'OCCUPIED' WHERE slot_id = ? "
                    + "AND UPPER(BTRIM(status)) = 'EMPTY'", slotId) != 1) {
                em.getTransaction().rollback();
                throw new WalkInException(409, "SLOT_UNAVAILABLE", "The selected slot was taken by another request.");
            }

            nativeUpdate(em,
                    "INSERT INTO parking_log (ticket_id, staff_id, action, action_time, note) "
                    + "VALUES (?, ?, 'CHECK_IN', LOCALTIMESTAMP(0), 'Walk-in check-in')",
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
                    "booking_id=" + bookingId + "; ticket_id=" + ticketId + "; status=OCCUPIED");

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
            String methodName = activePassId != null ? "Monthly Pass" : "Cash";
            Integer methodId = toNullableInt(nativeScalar(em, SQLCommands.PAYMENT_METHOD_ID_BY_NAME_NATIVE, methodName));
            if (methodId == null) {
                methodId = toInt(nativeScalar(em, SQLCommands.PAYMENT_INSERT_METHOD_NATIVE, methodName));
            }
            String pStatus = activePassId != null ? "VERIFIED" : "PENDING";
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
                        "INSERT INTO payment (ticket_id, payment_method_id, revenue_source, transaction_type, "
                        + "pricing_rule_id, base_fee, extra_hours_fee, peak_surcharge, overdue_fee, discount, "
                        + "billed_hours, status, payment_time, note) "
                        + "VALUES (?, ?, ?, 'CHARGE', ?, ?, ?, ?, ?, ?, ?, ?, LOCALTIMESTAMP(0), "
                        + "'Walk-in price snapshot created')",
                        ticketId, methodId, sourceName, fee.pricingRuleId,
                        activePassId != null ? java.math.BigDecimal.ZERO : fee.baseFee,
                        activePassId != null ? java.math.BigDecimal.ZERO : fee.extraHoursFee,
                        activePassId != null ? java.math.BigDecimal.ZERO : fee.peakSurcharge,
                        activePassId != null ? java.math.BigDecimal.ZERO : fee.overdueFee,
                        activePassId != null ? java.math.BigDecimal.ZERO : fee.discount,
                        fee.billedHours, pStatus);
            }
        } catch (Exception ignored) {
        }
    }

    private QrCardAssignment lockAvailableQrCard(EntityManager em, QRUtils.ParsedWalkInCard parsedCard) {
        Object[] row = nativeSingleRow(em,
                "SELECT card_id, card_code, status FROM qr_card "
                + "WHERE UPPER(BTRIM(card_code)) = ? AND qr_token = ? FOR UPDATE",
                parsedCard.getCardCode(), parsedCard.getToken());
        if (row == null) {
            throw new WalkInException(400, "QR_CARD_INVALID",
                    "This fixed QR card is not recognized. Use a registered walk-in card.");
        }
        int cardId = idOrNeg(row[0]);
        String status = toStr(row[2]).trim();
        if ("LOST".equalsIgnoreCase(status) || "DISABLED".equalsIgnoreCase(status)) {
            throw new WalkInException(409, "QR_CARD_UNAVAILABLE",
                    "This fixed QR card is unavailable. Use another registered card.");
        }
        long activeSessions = toLong(nativeScalar(em,
                "SELECT COUNT(*) FROM qr_card_session WHERE card_id = ? AND UPPER(BTRIM(status)) = 'ACTIVE'",
                cardId));
        if (!"AVAILABLE".equalsIgnoreCase(status) || activeSessions > 0L) {
            throw new WalkInException(409, "QR_CARD_IN_USE",
                    "This fixed QR card is already assigned to another active vehicle.");
        }
        return new QrCardAssignment(cardId, toStr(row[1]));
    }

    private void assignQrCard(EntityManager em, QrCardAssignment card, int ticketId, int staffId) {
        if (nativeUpdate(em,
                "UPDATE qr_card SET status = 'IN_USE', updated_at = LOCALTIMESTAMP(0) "
                + "WHERE card_id = ? AND status = 'AVAILABLE'",
                card.getCardId()) != 1) {
            throw new WalkInException(409, "QR_CARD_IN_USE",
                    "This fixed QR card was just assigned to another vehicle. Scan a different card.");
        }
        nativeUpdate(em,
                "INSERT INTO qr_card_session (card_id, ticket_id, assigned_by_staff_id, assigned_at, status) "
                + "VALUES (?, ?, ?, LOCALTIMESTAMP(0), 'ACTIVE')",
                card.getCardId(), ticketId, staffId);
    }

    private int findOrCreateCustomer(EntityManager em, String name, String email, boolean updateName) {
        String cleanEmail = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
        if (cleanEmail != null && cleanEmail.isEmpty()) {
            cleanEmail = null;
        }
        if (cleanEmail != null) {
            Integer existingId = toNullableInt(nativeScalar(em,
                    "SELECT customer_id FROM customer WHERE LOWER(BTRIM(email)) = ? "
                    + "ORDER BY customer_id LIMIT 1 FOR UPDATE", cleanEmail));
            if (existingId != null) {
                if (updateName && name != null && !name.trim().isEmpty()) {
                    nativeUpdate(em, "UPDATE customer SET name = ? WHERE customer_id = ?", name.trim(), existingId);
                }
                return existingId.intValue();
            }
        }
        String cleanName = (name == null || name.trim().isEmpty()) ? "Walk-in Guest" : name.trim();
        return idOrNeg(nativeScalar(em,
                "INSERT INTO customer (account_type, name, email, password_hash, address, status, created_at) "
                + "VALUES ('GUEST', ?, ?, NULL, NULL, 'ACTIVE', LOCALTIMESTAMP(0)) RETURNING customer_id",
                cleanName, cleanEmail));
    }

    private int findOrUpdateVehicle(EntityManager em, int customerId, int vehicleTypeId, String plate) {
        String normPlate = plate == null ? "" : plate.trim().toUpperCase(Locale.ROOT);
        Object[] existing = nativeSingleRow(em,
                "SELECT vehicle_id, customer_id FROM vehicle WHERE "
                + String.format(NORM_PLATE_EXPR, "license_plate") + " = " + String.format(NORM_PLATE_EXPR, "CAST(? AS varchar)")
                + " LIMIT 1 FOR UPDATE",
                normPlate);
        if (existing != null) {
            int vehicleId = idOrNeg(existing[0]);
            if (existing[1] == null && customerId > 0) {
                nativeUpdate(em,
                        "UPDATE vehicle SET customer_id = ?, vehicle_type_id = ?, license_plate = ? WHERE vehicle_id = ?",
                        customerId, vehicleTypeId, normPlate, vehicleId);
            } else {
                nativeUpdate(em,
                        "UPDATE vehicle SET vehicle_type_id = ?, license_plate = ? WHERE vehicle_id = ?",
                        vehicleTypeId, normPlate, vehicleId);
            }
            return vehicleId;
        }
        return idOrNeg(nativeScalar(em,
                "INSERT INTO vehicle (customer_id, vehicle_type_id, license_plate, created_at) "
                + "VALUES (?, ?, ?, LOCALTIMESTAMP(0)) RETURNING vehicle_id",
                customerId > 0 ? Integer.valueOf(customerId) : null, vehicleTypeId, normPlate));
    }

    private void recordAudit(EntityManager em, int staffId, String action, String targetType,
            int targetId, String detail) {
        nativeUpdate(em,
                "INSERT INTO audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                + "VALUES (?, ?, ?, ?, ?, LOCALTIMESTAMP(0))",
                staffId, action, targetType, String.valueOf(targetId), detail);
    }

    private WalkInResult loadResult(EntityManager em, int bookingId, boolean replayed) {
        Object[] row = nativeSingleRow(em,
                "SELECT b.booking_id, t.ticket_id, t.qr_code, s.slot_code, v.license_plate, vt.type_name, "
                + "COALESCE(c.name, 'Walk-in Guest'), COALESCE(c.email, ''), t.entry_time, qc.card_code, qc.qr_token "
                + "FROM booking b "
                + "JOIN ticket t ON t.booking_id = b.booking_id "
                + "JOIN customer c ON c.customer_id = b.customer_id "
                + "JOIN vehicle v ON v.vehicle_id = COALESCE(t.vehicle_id, b.vehicle_id) "
                + "JOIN parking_slot s ON s.slot_id = b.slot_id "
                + "JOIN vehicle_type vt ON vt.vehicle_type_id = v.vehicle_type_id "
                + "LEFT JOIN qr_card_session qcs ON qcs.ticket_id = t.ticket_id AND UPPER(BTRIM(qcs.status)) = 'ACTIVE' "
                + "LEFT JOIN qr_card qc ON qc.card_id = qcs.card_id "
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
