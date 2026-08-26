package dao;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityTransaction;
import utils.QRUtils;
import utils.PasswordUtils;
import utils.WalkInRequestValidator;

/**
 * Owns the atomic staff walk-in workflow. Booking, ticket, check-in, slot
 * occupancy, parking log, and audit records are committed together.
 */
public class WalkInJpaController implements Serializable {

    private final EntityManagerFactory emf;

    public WalkInJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public List<SlotOption> findAvailableSlots(int vehicleTypeId) {
        EntityManager em = emf.createEntityManager();
        try {
            // Returns every active slot matching the vehicle type with a map
            // status so the staff map can render Reserved/Occupied slots as
            // disabled (like the customer map). Only 'empty' slots are
            // selectable; createAndCheckIn re-validates availability in its
            // transaction.
            List rows = em.createNativeQuery(
                    "SELECT ps.slot_id, ps.slot_code, ps.slot_type, "
                    + "CASE "
                    + "WHEN LOWER(LTRIM(RTRIM(ps.status))) IN ('maintenance', 'out of service') THEN ps.status "
                    + "WHEN EXISTS (SELECT 1 FROM dbo.Booking bk "
                    + "WHERE bk.slot_id = ps.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(bk.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND bk.target_time < DATEADD(hour, 2, GETDATE()) "
                    + "AND COALESCE(bk.departure_time, DATEADD(hour, 2, bk.target_time)) > GETDATE()) "
                    + "THEN 'Reserved' "
                    + "WHEN EXISTS (SELECT 1 FROM dbo.Ticket t JOIN dbo.Booking bk2 ON t.booking_id = bk2.booking_id "
                    + "WHERE bk2.slot_id = ps.slot_id AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED')) "
                    + "THEN 'Reserved' "
                    + "WHEN EXISTS (SELECT 1 FROM dbo.Slot_hold sh "
                    + "WHERE sh.slot_id = ps.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(sh.status))) = 'active' AND sh.hold_until > GETDATE()) "
                    + "THEN 'Reserved' "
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
                    + "ORDER BY b.code, pa.area_code, ps.slot_code")
                    .setParameter(1, vehicleTypeId)
                    .getResultList();
            List<SlotOption> options = new ArrayList<SlotOption>();
            for (Object value : rows) {
                Object[] row = (Object[]) value;
                options.add(new SlotOption(toInt(row[0]), string(row[1]), string(row[2]), string(row[5]),
                        string(row[3]), toInt(row[4]), string(row[6]), toInt(row[7]), string(row[8]),
                        string(row[9]), toInt(row[10]), string(row[11]), string(row[12])));
            }
            return options;
        } finally {
            em.close();
        }
    }

    public List<QrCardOption> findAvailableQrCards() {
        EntityManager em = emf.createEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT card_code, qr_token FROM dbo.QR_card "
                    + "WHERE UPPER(LTRIM(RTRIM(status))) = 'AVAILABLE' AND active_ticket_id IS NULL "
                    + "ORDER BY card_code")
                    .getResultList();
            List<QrCardOption> options = new ArrayList<QrCardOption>();
            for (Object value : rows) {
                Object[] row = (Object[]) value;
                String cardCode = string(row[0]);
                options.add(new QrCardOption(cardCode, QRUtils.buildWalkInCardText(cardCode, string(row[1]))));
            }
            return options;
        } finally {
            em.close();
        }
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

        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();

            List existingRows = em.createNativeQuery(
                    "SELECT booking_id, customer_name, customer_email, license_plate, vehicle_type_id, slot_id, created_by_staff_id "
                    + "FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE idempotency_key = ?")
                    .setParameter(1, normalizedKey)
                    .getResultList();
            if (!existingRows.isEmpty()) {
                Object[] existing = (Object[]) existingRows.get(0);
                if (toInt(existing[6]) != staffId
                        || !normalizedName.equals(string(existing[1]))
                        || !normalizedEmail.equals(WalkInRequestValidator.normalizeEmail(string(existing[2])))
                        || !WalkInRequestValidator.plateKey(normalizedPlate)
                                .equals(WalkInRequestValidator.plateKey(string(existing[3])))
                        || toInt(existing[4]) != vehicleTypeId
                        || toInt(existing[5]) != slotId) {
                    rollback(transaction);
                    throw new WalkInException(409, "IDEMPOTENCY_KEY_REUSED",
                            "This Idempotency-Key was already used for a different walk-in request.");
                }
                WalkInResult replay = loadResult(em, toInt(existing[0]), true);
                transaction.commit();
                if (replay == null) {
                    throw new WalkInException(409, "INCOMPLETE_RETRY",
                            "The earlier walk-in request is incomplete and requires staff review.");
                }
                return replay;
            }

            Object[] blacklistMatches = (Object[]) em.createNativeQuery(
                    "SELECT "
                    + "CASE WHEN EXISTS (SELECT 1 FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE email_normalized = ?) THEN 1 ELSE 0 END, "
                    + "CASE WHEN EXISTS (SELECT 1 FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE license_plate_normalized = ?) THEN 1 ELSE 0 END, "
                    + "CASE WHEN EXISTS (SELECT 1 FROM dbo.Customer c WHERE "
                    + "LOWER(LTRIM(RTRIM(c.email))) = ? AND ("
                    + "EXISTS (SELECT 1 FROM dbo.Blacklist b WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE b.email_normalized = LOWER(NULLIF(LTRIM(RTRIM(c.email)), ''))) "
                    + "OR EXISTS (SELECT 1 FROM dbo.Vehicle v JOIN dbo.Blacklist b WITH (UPDLOCK, HOLDLOCK) "
                    + "ON b.license_plate_normalized = UPPER(REPLACE(REPLACE(REPLACE("
                    + "LTRIM(RTRIM(v.license_plate)), '-', ''), ' ', ''), '.', '')) "
                    + "WHERE v.customer_id = c.customer_id) "
                    + "OR EXISTS (SELECT 1 FROM dbo.Monthly_pass mp JOIN dbo.Blacklist b WITH (UPDLOCK, HOLDLOCK) "
                    + "ON b.license_plate_normalized = UPPER(REPLACE(REPLACE(REPLACE("
                    + "LTRIM(RTRIM(mp.license_plate)), '-', ''), ' ', ''), '.', '')) "
                    + "WHERE mp.customer_id = c.customer_id))) THEN 1 ELSE 0 END")
                    .setParameter(1, normalizedEmail)
                    .setParameter(2, WalkInRequestValidator.plateKey(normalizedPlate))
                    .setParameter(3, normalizedEmail)
                    .getSingleResult();
            boolean emailBlacklisted = toInt(blacklistMatches[0]) > 0;
            boolean licensePlateBlacklisted = toInt(blacklistMatches[1]) > 0;
            boolean accountBlacklisted = toInt(blacklistMatches[2]) > 0;
            if (emailBlacklisted || licensePlateBlacklisted || accountBlacklisted) {
                rollback(transaction);
                throw new WalkInException(403, "BLACKLISTED_CUSTOMER",
                        accountBlacklisted && !emailBlacklisted && !licensePlateBlacklisted
                                ? "This customer account contains a blacklisted email address or license plate"
                                : emailBlacklisted && licensePlateBlacklisted
                                ? "Mail and license plate are blacklisted"
                                : emailBlacklisted ? "Mail is blacklisted" : "License plate is blacklisted");
            }

            List vehicleTypes = em.createNativeQuery(
                    "SELECT type_name FROM dbo.Vehicle_type WHERE vehicle_type_id = ?")
                    .setParameter(1, vehicleTypeId)
                    .getResultList();
            if (vehicleTypes.isEmpty()) {
                rollback(transaction);
                throw new WalkInException(400, "INVALID_VEHICLE_TYPE", "The selected vehicle type does not exist.");
            }

            List slotRows = em.createNativeQuery(
                    "SELECT ps.slot_id, ps.slot_code, ps.slot_type, vt.type_name "
                    + "FROM dbo.Parking_slot ps WITH (UPDLOCK, HOLDLOCK, ROWLOCK) "
                    + "JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = ? "
                    + "WHERE ps.slot_id = ? AND LOWER(LTRIM(RTRIM(ps.status))) = 'empty' "
                    + "AND LOWER(LTRIM(RTRIM(ps.slot_type))) = LOWER(LTRIM(RTRIM(vt.type_name))) "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking b WITH (UPDLOCK, HOLDLOCK) "
                    + "WHERE b.slot_id = ps.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND b.target_time < DATEADD(hour, 2, GETDATE()) "
                    + "AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > GETDATE())")
                    .setParameter(1, vehicleTypeId)
                    .setParameter(2, slotId)
                    .getResultList();
            if (slotRows.isEmpty()) {
                rollback(transaction);
                throw new WalkInException(409, "SLOT_UNAVAILABLE",
                        "The selected slot is no longer available or does not fit this vehicle type.");
            }

            Number plateConflicts = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(license_plate)),'-',''),' ',''),'.','')) = "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(?)),'-',''),' ',''),'.','')) "
                    + "AND LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review')")
                    .setParameter(1, normalizedPlate)
                    .getSingleResult();
            if (plateConflicts.longValue() > 0L) {
                rollback(transaction);
                throw new WalkInException(409, "VEHICLE_ALREADY_ACTIVE",
                        "This vehicle already has an active or occupied booking.");
            }

            QrCardAssignment card = usePhysicalCard ? lockAvailableQrCard(em, parsedCard) : null;

            int customerId = findOrCreateCustomer(em, normalizedName, normalizedEmail,
                    customerName != null && !customerName.trim().isEmpty());
            int vehicleId = findOrUpdateVehicle(em, customerId, vehicleTypeId, normalizedPlate);

            // Check if vehicle has an active monthly pass valid for this slot's zone
            Integer activePassId = null;
            List passRows = em.createNativeQuery(
                    "SELECT TOP 1 mp.pass_id FROM dbo.Monthly_pass mp "
                    + "JOIN dbo.Monthly_pass_plan mpp ON mpp.plan_id = mp.plan_id "
                    + "JOIN dbo.Parking_slot ps ON ps.slot_id = ? "
                    + "WHERE UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(mp.license_plate)),'-',''),' ',''),'.','')) = "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(?)),'-',''),' ',''),'.','')) "
                    + "AND mp.status = 'ACTIVE' AND mp.end_date >= GETDATE() "
                    + "AND (mpp.area_id IS NULL OR mpp.area_id = ps.area_id) "
                    + "ORDER BY mp.end_date DESC")
                    .setParameter(1, slotId)
                    .setParameter(2, normalizedPlate)
                    .getResultList();
            if (!passRows.isEmpty()) {
                activePassId = ((Number) passRows.get(0)).intValue();
            }

            Object bookingValue = em.createNativeQuery(
                    "INSERT INTO dbo.Booking (customer_name, customer_email, license_plate, "
                    + "vehicle_type_id, slot_id, target_time, departure_time, created_at, status, payment_method, "
                    + "source_type, created_by_staff_id, idempotency_key, customer_id) "
                    + "OUTPUT INSERTED.booking_id VALUES (?, ?, ?, ?, ?, GETDATE(), NULL, "
                    + "GETDATE(), 'occupied', ?, 'WALK_IN', ?, ?, ?)")
                    .setParameter(1, normalizedName)
                    .setParameter(2, normalizedEmail)
                    .setParameter(3, normalizedPlate)
                    .setParameter(4, vehicleTypeId)
                    .setParameter(5, slotId)
                    .setParameter(6, activePassId != null ? "MonthlyPass" : "Cash")
                    .setParameter(7, staffId)
                    .setParameter(8, normalizedKey)
                    .setParameter(9, customerId > 0 ? customerId : null)
                    .getSingleResult();
            int bookingId = toInt(bookingValue);

            String ticketCode = QRUtils.generateTicketCode();
            String claimToken = QRUtils.generateToken();
            String qrToken = QRUtils.deriveToken(ticketCode);
            Object ticketValue = em.createNativeQuery(
                    "INSERT INTO dbo.Ticket (booking_id, vehicle_id, check_in_by, entry_time, license_plate_snapshot, "
                    + "qr_code, status, note, ticket_type, monthly_pass_id, ticket_code, guest_claim_token) OUTPUT INSERTED.ticket_id "
                    + "VALUES (?, ?, ?, GETDATE(), ?, ?, 'CHECKED_IN', ?, ?, ?, ?, ?)")
                    .setParameter(1, bookingId)
                    .setParameter(2, vehicleId)
                    .setParameter(3, staffId)
                    .setParameter(4, normalizedPlate)
                    .setParameter(5, qrToken)
                    .setParameter(6, activePassId != null ? "SOURCE=WALK_IN_MONTHLY_PASS" : "SOURCE=WALK_IN")
                    .setParameter(7, activePassId != null ? "MONTHLY_PASS" : "WALK_IN")
                    .setParameter(8, activePassId)
                    .setParameter(9, ticketCode)
                    .setParameter(10, claimToken)
                    .getSingleResult();
            int ticketId = toInt(ticketValue);
            String qrText = QRUtils.buildQrText(ticketId, qrToken);
            em.createNativeQuery("UPDATE dbo.Ticket SET qr_code = ? WHERE ticket_id = ?")
                    .setParameter(1, qrText)
                    .setParameter(2, ticketId)
                    .executeUpdate();

            // Snapshot rate plan pricing into dbo.Payment
            try {
                int methodId = activePassId != null ? 3 : 1; // 3=MonthlyPass, 1=Cash
                String pStatus = activePassId != null ? "Verified" : "Pending";
                String sourceName = activePassId != null ? "MONTHLY_PASS" : "WALK_IN";
                dao.PricingrulesJpaController pricingDao = utils.JpaFactory.getPricingrulesController();
                if (pricingDao != null) {
                    dao.PricingrulesJpaController.FeeBreakdown fee = pricingDao.calculateFee(
                            vehicleTypeId, new java.util.Date(), new java.util.Date(System.currentTimeMillis() + 3600 * 1000L),
                            null, utils.JpaFactory.getSystemConfigController());
                    if (fee != null) {
                        em.createNativeQuery(
                                "INSERT INTO dbo.Payment (ticket_id,payment_method_id,amount,discount,final_amount,status,note,"
                                + "revenue_source,pricing_rule_id,rate_revision,snapshot_first_hour_price,snapshot_next_hour_price,"
                                + "snapshot_max_daily_price,snapshot_rounding_minutes,price_snapshot_at,base_fee,extra_hours_fee,"
                                + "peak_surcharge,overdue_fee,billed_hours) VALUES (?,?,?,?,?,?,N'Walk-in price snapshot created',"
                                + "?,?,?,?,?,?,?,GETDATE(),?,?,?,?,?)")
                                .setParameter(1, ticketId).setParameter(2, methodId)
                                .setParameter(3, fee.finalAmount.add(fee.discount)).setParameter(4, fee.discount)
                                .setParameter(5, activePassId != null ? java.math.BigDecimal.ZERO : fee.finalAmount).setParameter(6, pStatus).setParameter(7, sourceName)
                                .setParameter(8, fee.pricingRuleId).setParameter(9, fee.rateRevision)
                                .setParameter(10, fee.snapshotFirstHourPrice).setParameter(11, fee.snapshotNextHourPrice)
                                .setParameter(12, fee.snapshotMaxDailyPrice).setParameter(13, fee.snapshotRoundingMinutes)
                                .setParameter(14, fee.baseFee).setParameter(15, fee.extraHoursFee)
                                .setParameter(16, fee.peakSurcharge).setParameter(17, fee.overdueFee)
                                .setParameter(18, fee.billedHours).executeUpdate();
                    }
                }
            } catch (Exception ex) {
                // non-fatal snapshot fallback
            }

            if (usePhysicalCard && card != null) {
                assignQrCard(em, card, ticketId, staffId);
            }

            int occupied = em.createNativeQuery(
                    "UPDATE dbo.Parking_slot SET status = 'Occupied' WHERE slot_id = ? "
                    + "AND LOWER(LTRIM(RTRIM(status))) = 'empty'")
                    .setParameter(1, slotId)
                    .executeUpdate();
            if (occupied != 1) {
                rollback(transaction);
                throw new WalkInException(409, "SLOT_UNAVAILABLE",
                        "The selected slot was taken by another request.");
            }

            em.createNativeQuery(
                    "INSERT INTO dbo.Parking_log (ticket_id, staff_id, action, action_time, note) "
                    + "VALUES (?, ?, 'CHECK_IN', GETDATE(), 'Walk-in check-in')")
                    .setParameter(1, ticketId)
                    .setParameter(2, staffId)
                    .executeUpdate();
            recordAudit(em, staffId, "WALK_IN_CREATED", "Booking", bookingId,
                    "source=WALK_IN; ticket_id=" + ticketId + "; slot_id=" + slotId);
            recordAudit(em, staffId, "WALK_IN_TICKET_ISSUED", "Ticket", ticketId,
                    "booking_id=" + bookingId + "; vehicle_id=" + vehicleId);
            if (usePhysicalCard && card != null) {
                recordAudit(em, staffId, "WALK_IN_QR_CARD_ASSIGNED", "QR_card", card.getCardId(),
                        "card_code=" + card.getCardCode() + "; ticket_id=" + ticketId);
            }
            recordAudit(em, staffId, "WALK_IN_CHECK_IN", "ParkingSlot", slotId,
                    "booking_id=" + bookingId + "; ticket_id=" + ticketId + "; status=Occupied");

            WalkInResult result = loadResult(em, bookingId, false);
            if (result == null) {
                rollback(transaction);
                throw new WalkInException(500, "WALK_IN_RESULT_MISSING",
                        "The completed walk-in could not be verified.");
            }
            transaction.commit();
            return result;
        } catch (WalkInException exception) {
            rollback(transaction);
            throw exception;
        } catch (RuntimeException exception) {
            rollback(transaction);
            throw exception;
        } finally {
            em.close();
        }
    }

    private QrCardAssignment lockAvailableQrCard(EntityManager em, QRUtils.ParsedWalkInCard parsedCard) {
        List rows = em.createNativeQuery(
                "SELECT card_id, card_code, qr_token, status, active_ticket_id "
                + "FROM dbo.QR_card WITH (UPDLOCK, HOLDLOCK, ROWLOCK) "
                + "WHERE UPPER(LTRIM(RTRIM(card_code))) = ? AND qr_token = ?")
                .setParameter(1, parsedCard.getCardCode())
                .setParameter(2, parsedCard.getToken())
                .getResultList();
        if (rows.isEmpty()) {
            throw new WalkInException(400, "QR_CARD_INVALID",
                    "This fixed QR card is not recognized. Use a registered walk-in card.");
        }
        Object[] row = (Object[]) rows.get(0);
        String status = string(row[3]).trim();
        boolean hasActiveTicket = row[4] != null;
        if ("LOST".equalsIgnoreCase(status) || "DISABLED".equalsIgnoreCase(status)) {
            throw new WalkInException(409, "QR_CARD_UNAVAILABLE",
                    "This fixed QR card is unavailable. Use another registered card.");
        }
        if (!"AVAILABLE".equalsIgnoreCase(status) || hasActiveTicket) {
            throw new WalkInException(409, "QR_CARD_IN_USE",
                    "This fixed QR card is already assigned to another active vehicle.");
        }
        return new QrCardAssignment(toInt(row[0]), string(row[1]), string(row[2]));
    }

    private void assignQrCard(EntityManager em, QrCardAssignment card, int ticketId, int staffId) {
        int updated = em.createNativeQuery(
                "UPDATE dbo.QR_card SET status = 'IN_USE', active_ticket_id = ?, updated_at = SYSDATETIME() "
                + "WHERE card_id = ? AND status = 'AVAILABLE' AND active_ticket_id IS NULL")
                .setParameter(1, ticketId)
                .setParameter(2, card.getCardId())
                .executeUpdate();
        if (updated != 1) {
            throw new WalkInException(409, "QR_CARD_IN_USE",
                    "This fixed QR card was just assigned to another vehicle. Scan a different card.");
        }
        em.createNativeQuery(
                "INSERT INTO dbo.QR_card_session (card_id, ticket_id, assigned_by_staff_id, assigned_at, status) "
                + "VALUES (?, ?, ?, SYSDATETIME(), 'ACTIVE')")
                .setParameter(1, card.getCardId())
                .setParameter(2, ticketId)
                .setParameter(3, staffId)
                .executeUpdate();
    }

    private int findOrCreateCustomer(EntityManager em, String name, String email, boolean updateName) {
        if (email == null || email.trim().isEmpty()) {
            return -1;
        }
        List rows = em.createNativeQuery(
                "SELECT TOP 1 customer_id FROM dbo.Customer WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE LOWER(email) = LOWER(?) ORDER BY customer_id")
                .setParameter(1, email)
                .getResultList();
        if (!rows.isEmpty()) {
            int customerId = toInt(rows.get(0));
            if (updateName) {
                em.createNativeQuery("UPDATE dbo.Customer SET name = ? WHERE customer_id = ?")
                        .setParameter(1, name)
                        .setParameter(2, customerId)
                        .executeUpdate();
            }
            return customerId;
        }
        // password_hash is NOT NULL with no default: new walk-in customers get
        // a random PBKDF2 hash so the row is valid but the account cannot be
        // signed into (a password reset is required to log in).
        String placeholderHash = PasswordUtils.hash(java.util.UUID.randomUUID().toString());
        return toInt(em.createNativeQuery(
                "INSERT INTO dbo.Customer (name, email, password_hash, address, created_at) "
                + "OUTPUT INSERTED.customer_id VALUES (?, ?, ?, NULL, GETDATE())")
                .setParameter(1, name)
                .setParameter(2, email)
                .setParameter(3, placeholderHash)
                .getSingleResult());
    }

    private int findOrUpdateVehicle(EntityManager em, int customerId, int vehicleTypeId, String plate) {
        List rows = em.createNativeQuery(
                "SELECT vehicle_id FROM dbo.Vehicle WITH (UPDLOCK, HOLDLOCK) WHERE "
                + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(license_plate)),'-',''),' ',''),'.','')) = "
                + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(?)),'-',''),' ',''),'.',''))")
                .setParameter(1, plate)
                .getResultList();
        if (!rows.isEmpty()) {
            int vehicleId = toInt(rows.get(0));
            if (customerId > 0) {
                em.createNativeQuery(
                        "UPDATE dbo.Vehicle SET customer_id = ?, vehicle_type_id = ?, license_plate = ? WHERE vehicle_id = ?")
                        .setParameter(1, customerId)
                        .setParameter(2, vehicleTypeId)
                        .setParameter(3, plate)
                        .setParameter(4, vehicleId)
                        .executeUpdate();
            } else {
                em.createNativeQuery(
                        "UPDATE dbo.Vehicle SET vehicle_type_id = ?, license_plate = ? WHERE vehicle_id = ?")
                        .setParameter(1, vehicleTypeId)
                        .setParameter(2, plate)
                        .setParameter(3, vehicleId)
                        .executeUpdate();
            }
            return vehicleId;
        }
        return toInt(em.createNativeQuery(
                "INSERT INTO dbo.Vehicle (customer_id, vehicle_type_id, license_plate, created_at) "
                + "OUTPUT INSERTED.vehicle_id VALUES (?, ?, ?, GETDATE())")
                .setParameter(1, customerId > 0 ? customerId : null)
                .setParameter(2, vehicleTypeId)
                .setParameter(3, plate)
                .getSingleResult());
    }

    private void recordAudit(EntityManager em, int staffId, String action, String targetType,
            int targetId, String detail) {
        em.createNativeQuery(
                "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                + "VALUES (?, ?, ?, ?, ?, SYSDATETIME())")
                .setParameter(1, staffId)
                .setParameter(2, action)
                .setParameter(3, targetType)
                .setParameter(4, String.valueOf(targetId))
                .setParameter(5, detail)
                .executeUpdate();
    }

    private WalkInResult loadResult(EntityManager em, int bookingId, boolean replayed) {
        List rows = em.createNativeQuery(
                "SELECT b.booking_id, t.ticket_id, t.qr_code, s.slot_code, b.license_plate, vt.type_name, "
                + "b.customer_name, b.customer_email, t.entry_time, qc.card_code, qc.qr_token "
                + "FROM dbo.Booking b JOIN dbo.Ticket t ON t.booking_id = b.booking_id "
                + "JOIN dbo.Parking_slot s ON s.slot_id = b.slot_id "
                + "JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = b.vehicle_type_id "
                + "LEFT JOIN dbo.QR_card qc ON qc.active_ticket_id = t.ticket_id "
                + "WHERE b.booking_id = ? AND b.source_type = 'WALK_IN'")
                .setParameter(1, bookingId)
                .getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        Object[] row = (Object[]) rows.get(0);
        String cardCode = string(row[9]);
        String cardToken = string(row[10]);
        return new WalkInResult(toInt(row[0]), toInt(row[1]), string(row[2]), string(row[3]),
                string(row[4]), string(row[5]), string(row[6]), string(row[7]), string(row[8]),
                cardCode, cardCode.isEmpty() ? "" : QRUtils.buildWalkInCardText(cardCode, cardToken), replayed);
    }

    private void rollback(EntityTransaction transaction) {
        if (transaction != null && transaction.isActive()) {
            transaction.rollback();
        }
    }

    private int toInt(Object value) {
        if (value == null) return -1;
        return value instanceof Number ? ((Number) value).intValue() : Integer.parseInt(value.toString());
    }

    private String string(Object value) {
        return value == null ? "" : value.toString();
    }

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

        public SlotOption(int slotId, String slotCode, String slotType, String areaCode, String status,
                int areaId, String mapLayout, int floorId, String floorName, String floorCode,
                int buildingId, String buildingCode, String buildingName) {
            this.slotId = slotId;
            this.slotCode = slotCode;
            this.slotType = slotType;
            this.areaCode = areaCode;
            this.status = status;
            this.areaId = areaId;
            this.mapLayout = mapLayout;
            this.floorId = floorId;
            this.floorName = floorName;
            this.floorCode = floorCode;
            this.buildingId = buildingId;
            this.buildingCode = buildingCode;
            this.buildingName = buildingName;
        }

        public int getSlotId() { return slotId; }
        public String getSlotCode() { return slotCode; }
        public String getSlotType() { return slotType; }
        public String getAreaCode() { return areaCode; }
        public String getStatus() { return status; }
        public int getAreaId() { return areaId; }
        public String getMapLayout() { return mapLayout; }
        public int getFloorId() { return floorId; }
        public String getFloorName() { return floorName; }
        public String getFloorCode() { return floorCode; }
        public int getBuildingId() { return buildingId; }
        public String getBuildingCode() { return buildingCode; }
        public String getBuildingName() { return buildingName; }
    }

    public static final class QrCardOption {
        private final String cardCode;
        private final String qrCardText;

        public QrCardOption(String cardCode, String qrCardText) {
            this.cardCode = cardCode;
            this.qrCardText = qrCardText;
        }

        public String getCardCode() { return cardCode; }
        public String getQrCardText() { return qrCardText; }
    }

    private static final class QrCardAssignment {
        private final int cardId;
        private final String cardCode;
        private final String token;

        private QrCardAssignment(int cardId, String cardCode, String token) {
            this.cardId = cardId;
            this.cardCode = cardCode;
            this.token = token;
        }

        public int getCardId() { return cardId; }
        public String getCardCode() { return cardCode; }
        public String getToken() { return token; }
    }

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

        public WalkInResult(int bookingId, int ticketId, String qrText, String slotCode,
                String licensePlate, String vehicleType, String customerName,
                String customerEmail, String entryTime, String qrCardCode, String qrCardText, boolean replayed) {
            this.bookingId = bookingId;
            this.ticketId = ticketId;
            this.qrText = qrText;
            this.slotCode = slotCode;
            this.licensePlate = licensePlate;
            this.vehicleType = vehicleType;
            this.customerName = customerName;
            this.customerEmail = customerEmail;
            this.entryTime = entryTime;
            this.qrCardCode = qrCardCode;
            this.qrCardText = qrCardText;
            this.replayed = replayed;
        }

        public int getBookingId() { return bookingId; }
        public int getTicketId() { return ticketId; }
        public String getQrText() { return qrText; }
        public String getSlotCode() { return slotCode; }
        public String getLicensePlate() { return licensePlate; }
        public String getVehicleType() { return vehicleType; }
        public String getCustomerName() { return customerName; }
        public String getCustomerEmail() { return customerEmail; }
        public String getEntryTime() { return entryTime; }
        public String getQrCardCode() { return qrCardCode; }
        public String getQrCardText() { return qrCardText; }
        public boolean isReplayed() { return replayed; }
    }

    public static final class WalkInException extends RuntimeException {
        private final int httpStatus;
        private final String code;

        public WalkInException(int httpStatus, String code, String message) {
            super(message);
            this.httpStatus = httpStatus;
            this.code = code;
        }

        public int getHttpStatus() { return httpStatus; }
        public String getCode() { return code; }
    }
}
