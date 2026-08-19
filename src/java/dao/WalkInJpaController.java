package dao;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityTransaction;
import utils.QRUtils;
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
            List rows = em.createNativeQuery(
                    "SELECT ps.slot_id, ps.slot_code, ps.slot_type, pa.area_code "
                    + "FROM dbo.Parking_slot ps "
                    + "JOIN dbo.Parking_area pa ON pa.area_id = ps.area_id "
                    + "JOIN dbo.Vehicle_type vt ON vt.vehicle_type_id = ? "
                    + "WHERE LOWER(LTRIM(RTRIM(ps.status))) = 'empty' "
                    + "AND LOWER(LTRIM(RTRIM(ps.slot_type))) = LOWER(LTRIM(RTRIM(vt.type_name))) "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking b WHERE b.slot_id = ps.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND b.target_time < DATEADD(hour, 2, GETDATE()) "
                    + "AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > GETDATE()) "
                    + "ORDER BY pa.area_code, ps.slot_code")
                    .setParameter(1, vehicleTypeId)
                    .getResultList();
            List<SlotOption> options = new ArrayList<SlotOption>();
            for (Object value : rows) {
                Object[] row = (Object[]) value;
                options.add(new SlotOption(toInt(row[0]), string(row[1]), string(row[2]), string(row[3])));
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

    public WalkInResult createAndCheckIn(String customerName, String phone, String email, String licensePlate,
            int vehicleTypeId, int slotId, int staffId, String idempotencyKey, String qrCardText) {
        String normalizedName = WalkInRequestValidator.normalizeCustomerName(customerName);
        String normalizedPhone = WalkInRequestValidator.normalizePhone(phone);
        String normalizedEmail = WalkInRequestValidator.normalizeEmail(email);
        String normalizedPlate = WalkInRequestValidator.normalizeLicensePlate(licensePlate);
        String normalizedKey = idempotencyKey.trim();
        QRUtils.ParsedWalkInCard parsedCard = QRUtils.parseWalkInCard(qrCardText);
        if (parsedCard == null) {
            throw new WalkInException(400, "QR_CARD_INVALID",
                    "Scan a valid fixed walk-in QR card before creating the ticket.");
        }

        EntityManager em = emf.createEntityManager();
        EntityTransaction transaction = em.getTransaction();
        try {
            transaction.begin();

            List existingRows = em.createNativeQuery(
                    "SELECT booking_id, customer_name, customer_phone, customer_email, license_plate, vehicle_type_id, slot_id, created_by_staff_id "
                    + "FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE idempotency_key = ?")
                    .setParameter(1, normalizedKey)
                    .getResultList();
            if (!existingRows.isEmpty()) {
                Object[] existing = (Object[]) existingRows.get(0);
                if (toInt(existing[7]) != staffId
                        || !normalizedName.equals(string(existing[1]))
                        || !normalizedPhone.equals(string(existing[2]))
                        || !normalizedEmail.equals(WalkInRequestValidator.normalizeEmail(string(existing[3])))
                        || !WalkInRequestValidator.plateKey(normalizedPlate)
                                .equals(WalkInRequestValidator.plateKey(string(existing[4])))
                        || toInt(existing[5]) != vehicleTypeId
                        || toInt(existing[6]) != slotId) {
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

            QrCardAssignment card = lockAvailableQrCard(em, parsedCard);

            int customerId = findOrCreateCustomer(em, normalizedName, normalizedPhone, normalizedEmail,
                    customerName != null && !customerName.trim().isEmpty());
            int vehicleId = findOrUpdateVehicle(em, customerId, vehicleTypeId, normalizedPlate);

            // Check if vehicle has an active monthly pass
            Integer activePassId = null;
            List passRows = em.createNativeQuery(
                    "SELECT TOP 1 pass_id FROM dbo.Monthly_pass WHERE "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(license_plate)),'-',''),' ',''),'.','')) = "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(?)),'-',''),' ',''),'.','')) "
                    + "AND status = 'ACTIVE' AND end_date >= GETDATE() "
                    + "ORDER BY end_date DESC")
                    .setParameter(1, normalizedPlate)
                    .getResultList();
            if (!passRows.isEmpty()) {
                activePassId = ((Number) passRows.get(0)).intValue();
            }

            Object bookingValue = em.createNativeQuery(
                    "INSERT INTO dbo.Booking (customer_name, customer_phone, customer_email, license_plate, "
                    + "vehicle_type_id, slot_id, target_time, departure_time, created_at, status, payment_method, "
                    + "source_type, created_by_staff_id, idempotency_key, customer_id) "
                    + "OUTPUT INSERTED.booking_id VALUES (?, ?, ?, ?, ?, ?, GETDATE(), DATEADD(hour, 2, GETDATE()), "
                    + "GETDATE(), 'occupied', ?, 'WALK_IN', ?, ?, ?)")
                    .setParameter(1, normalizedName)
                    .setParameter(2, normalizedPhone)
                    .setParameter(3, normalizedEmail)
                    .setParameter(4, normalizedPlate)
                    .setParameter(5, vehicleTypeId)
                    .setParameter(6, slotId)
                    .setParameter(7, activePassId != null ? "MonthlyPass" : "Cash")
                    .setParameter(8, staffId)
                    .setParameter(9, normalizedKey)
                    .setParameter(10, customerId > 0 ? customerId : null)
                    .getSingleResult();
            int bookingId = toInt(bookingValue);

            String qrToken = QRUtils.generateToken();
            Object ticketValue = em.createNativeQuery(
                    "INSERT INTO dbo.Ticket (booking_id, vehicle_id, check_in_by, entry_time, license_plate_snapshot, "
                    + "qr_code, qr_token, status, note, ticket_type, monthly_pass_id) OUTPUT INSERTED.ticket_id "
                    + "VALUES (?, ?, ?, GETDATE(), ?, ?, ?, 'CHECKED_IN', ?, ?, ?)")
                    .setParameter(1, bookingId)
                    .setParameter(2, vehicleId)
                    .setParameter(3, staffId)
                    .setParameter(4, normalizedPlate)
                    .setParameter(5, qrToken)
                    .setParameter(6, qrToken)
                    .setParameter(7, activePassId != null ? "SOURCE=WALK_IN_MONTHLY_PASS" : "SOURCE=WALK_IN")
                    .setParameter(8, activePassId != null ? "MONTHLY_PASS" : "WALK_IN")
                    .setParameter(9, activePassId)
                    .getSingleResult();
            int ticketId = toInt(ticketValue);
            String qrText = QRUtils.buildQrText(ticketId, qrToken);
            em.createNativeQuery("UPDATE dbo.Ticket SET qr_code = ? WHERE ticket_id = ?")
                    .setParameter(1, qrText)
                    .setParameter(2, ticketId)
                    .executeUpdate();

            assignQrCard(em, card, ticketId, staffId);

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
            recordAudit(em, staffId, "WALK_IN_QR_CARD_ASSIGNED", "QR_card", card.getCardId(),
                    "card_code=" + card.getCardCode() + "; ticket_id=" + ticketId);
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

    private int findOrCreateCustomer(EntityManager em, String name, String phone, String email, boolean updateName) {
        if (phone == null || phone.trim().isEmpty() || email == null || email.trim().isEmpty()) {
            return -1;
        }
        List rows = em.createNativeQuery(
                "SELECT TOP 1 customer_id FROM dbo.Customer WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE phone = ? ORDER BY customer_id")
                .setParameter(1, phone)
                .getResultList();
        if (!rows.isEmpty()) {
            int customerId = toInt(rows.get(0));
            if (updateName) {
                em.createNativeQuery("UPDATE dbo.Customer SET name = ?, email = ? WHERE customer_id = ?")
                        .setParameter(1, name)
                        .setParameter(2, email)
                        .setParameter(3, customerId)
                        .executeUpdate();
            } else {
                em.createNativeQuery("UPDATE dbo.Customer SET email = ? WHERE customer_id = ?")
                        .setParameter(1, email)
                        .setParameter(2, customerId)
                        .executeUpdate();
            }
            return customerId;
        }
        return toInt(em.createNativeQuery(
                "INSERT INTO dbo.Customer (name, phone, email, address, created_at) "
                + "OUTPUT INSERTED.customer_id VALUES (?, ?, ?, NULL, GETDATE())")
                .setParameter(1, name)
                .setParameter(2, phone)
                .setParameter(3, email)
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
                + "b.customer_name, b.customer_phone, b.customer_email, t.entry_time, qc.card_code, qc.qr_token "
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
        String cardCode = string(row[10]);
        String cardToken = string(row[11]);
        return new WalkInResult(toInt(row[0]), toInt(row[1]), string(row[2]), string(row[3]),
                string(row[4]), string(row[5]), string(row[6]), string(row[7]), string(row[8]), string(row[9]),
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

        public SlotOption(int slotId, String slotCode, String slotType, String areaCode) {
            this.slotId = slotId;
            this.slotCode = slotCode;
            this.slotType = slotType;
            this.areaCode = areaCode;
        }

        public int getSlotId() { return slotId; }
        public String getSlotCode() { return slotCode; }
        public String getSlotType() { return slotType; }
        public String getAreaCode() { return areaCode; }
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
        private final String customerPhone;
        private final String customerEmail;
        private final String entryTime;
        private final String qrCardCode;
        private final String qrCardText;
        private final boolean replayed;

        public WalkInResult(int bookingId, int ticketId, String qrText, String slotCode,
                String licensePlate, String vehicleType, String customerName, String customerPhone,
                String customerEmail, String entryTime, String qrCardCode, String qrCardText, boolean replayed) {
            this.bookingId = bookingId;
            this.ticketId = ticketId;
            this.qrText = qrText;
            this.slotCode = slotCode;
            this.licensePlate = licensePlate;
            this.vehicleType = vehicleType;
            this.customerName = customerName;
            this.customerPhone = customerPhone;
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
        public String getCustomerPhone() { return customerPhone; }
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
