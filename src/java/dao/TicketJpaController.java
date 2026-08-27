/* ── Class Header ───────────────────────── */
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
import dto.Staff;
import dto.Vehicle;
import dto.Payment;
import dto.Parkinglog;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import dto.Refundexception;
import dto.Ticket;
import dto.OverstayDebt;
import service.OverstayDebtPolicy;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import utils.QRUtils;
import utils.JpaFactory;
import constants.SQLCommands;
import utils.FeeCalculator;
import utils.RevenueSource;

/**
 * Controller class for managing Ticket entities via JPA.
 * Responsible for generating tickets, associating them with bookings/payments, 
 * processing QR scans, and maintaining persistence relationships.
 *
 * @author Walter Otter
 */
public class TicketJpaController implements Serializable {

    public TicketJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    private static final Object TICKET_LOCK = new Object();

    /**
     * Instantiates a new EntityManager from the assigned factory.
     * Starts the persistence scope needed for interactions.
     *
     * @return a valid EntityManager object
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Core CRUD Operations ───────────────────────── */

    /**
     * Persists a new Ticket object into the database.
     * Manages incoming references connecting staff, vehicles, payments, and logs.
     *
     * @param ticket the new ticket to add
     * @throws PreexistingEntityException if a duplicate ticket is detected
     * @throws Exception if persistence fails inside the transaction
     */
    public void create(Ticket ticket) throws PreexistingEntityException, Exception {
        if (ticket.getParkinglogList() == null) {
            ticket.setParkinglogList(new ArrayList<Parkinglog>());
        }
        if (ticket.getRefundexceptionList() == null) {
            ticket.setRefundexceptionList(new ArrayList<Refundexception>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            // Bind relationships to tracked database instances
            Staff checkInBy = ticket.getCheckInBy();
            if (checkInBy != null) {
                checkInBy = em.getReference(checkInBy.getClass(), checkInBy.getStaffId());
                ticket.setCheckInBy(checkInBy);
            }
            Staff checkOutBy = ticket.getCheckOutBy();
            if (checkOutBy != null) {
                checkOutBy = em.getReference(checkOutBy.getClass(), checkOutBy.getStaffId());
                ticket.setCheckOutBy(checkOutBy);
            }
            Vehicle vehicleId = ticket.getVehicleId();
            if (vehicleId != null) {
                vehicleId = em.getReference(vehicleId.getClass(), vehicleId.getVehicleId());
                ticket.setVehicleId(vehicleId);
            }
            Payment payment = ticket.getPayment();
            if (payment != null) {
                payment = em.getReference(payment.getClass(), payment.getPaymentId());
                ticket.setPayment(payment);
            }
            List<Parkinglog> attachedParkinglogList = new ArrayList<Parkinglog>();
            for (Parkinglog parkinglogListParkinglogToAttach : ticket.getParkinglogList()) {
                parkinglogListParkinglogToAttach = em.getReference(parkinglogListParkinglogToAttach.getClass(), parkinglogListParkinglogToAttach.getLogId());
                attachedParkinglogList.add(parkinglogListParkinglogToAttach);
            }
            ticket.setParkinglogList(attachedParkinglogList);
            List<Refundexception> attachedRefundexceptionList = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionListRefundexceptionToAttach : ticket.getRefundexceptionList()) {
                refundexceptionListRefundexceptionToAttach = em.getReference(refundexceptionListRefundexceptionToAttach.getClass(), refundexceptionListRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionList.add(refundexceptionListRefundexceptionToAttach);
            }
            ticket.setRefundexceptionList(attachedRefundexceptionList);
            // Execute storage
            em.persist(ticket);
            // Maintain inverse entity dependencies gracefully
            if (checkInBy != null) {
                checkInBy.getTicketList().add(ticket);
                checkInBy = em.merge(checkInBy);
            }
            if (checkOutBy != null) {
                checkOutBy.getTicketList().add(ticket);
                checkOutBy = em.merge(checkOutBy);
            }
            if (vehicleId != null) {
                vehicleId.getTicketList().add(ticket);
                vehicleId = em.merge(vehicleId);
            }
            if (payment != null) {
                Ticket oldTicketIdOfPayment = payment.getTicketId();
                if (oldTicketIdOfPayment != null) {
                    oldTicketIdOfPayment.setPayment(null);
                    oldTicketIdOfPayment = em.merge(oldTicketIdOfPayment);
                }
                payment.setTicketId(ticket);
                payment = em.merge(payment);
            }
            for (Parkinglog parkinglogListParkinglog : ticket.getParkinglogList()) {
                Ticket oldTicketIdOfParkinglogListParkinglog = parkinglogListParkinglog.getTicketId();
                parkinglogListParkinglog.setTicketId(ticket);
                parkinglogListParkinglog = em.merge(parkinglogListParkinglog);
                if (oldTicketIdOfParkinglogListParkinglog != null) {
                    oldTicketIdOfParkinglogListParkinglog.getParkinglogList().remove(parkinglogListParkinglog);
                    oldTicketIdOfParkinglogListParkinglog = em.merge(oldTicketIdOfParkinglogListParkinglog);
                }
            }
            for (Refundexception refundexceptionListRefundexception : ticket.getRefundexceptionList()) {
                Ticket oldTicketIdOfRefundexceptionListRefundexception = refundexceptionListRefundexception.getTicketId();
                refundexceptionListRefundexception.setTicketId(ticket);
                refundexceptionListRefundexception = em.merge(refundexceptionListRefundexception);
                if (oldTicketIdOfRefundexceptionListRefundexception != null) {
                    oldTicketIdOfRefundexceptionListRefundexception.getRefundexceptionList().remove(refundexceptionListRefundexception);
                    oldTicketIdOfRefundexceptionListRefundexception = em.merge(oldTicketIdOfRefundexceptionListRefundexception);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findTicket(ticket.getTicketId()) != null) {
                throw new PreexistingEntityException("Ticket " + ticket + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Edits a Ticket entity while guarding constraint connections.
     *
     * @param ticket the ticket holding updated attributes
     * @throws IllegalOrphanException if updating dislocates requisite connections
     * @throws NonexistentEntityException if the ticket is missing
     * @throws Exception if mapping breaks within the database transaction
     */
    public void edit(Ticket ticket) throws IllegalOrphanException, NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Ticket persistentTicket = em.find(Ticket.class, ticket.getTicketId());
            Staff checkInByOld = persistentTicket.getCheckInBy();
            Staff checkInByNew = ticket.getCheckInBy();
            Staff checkOutByOld = persistentTicket.getCheckOutBy();
            Staff checkOutByNew = ticket.getCheckOutBy();
            Vehicle vehicleIdOld = persistentTicket.getVehicleId();
            Vehicle vehicleIdNew = ticket.getVehicleId();
            Payment paymentOld = persistentTicket.getPayment();
            Payment paymentNew = ticket.getPayment();
            List<Parkinglog> parkinglogListOld = persistentTicket.getParkinglogList();
            List<Parkinglog> parkinglogListNew = ticket.getParkinglogList();
            List<Refundexception> refundexceptionListOld = persistentTicket.getRefundexceptionList();
            List<Refundexception> refundexceptionListNew = ticket.getRefundexceptionList();
            List<String> illegalOrphanMessages = null;
            if (paymentOld != null && !paymentOld.equals(paymentNew)) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("You must retain Payment " + paymentOld + " since its ticketId field is not nullable.");
            }
            for (Parkinglog parkinglogListOldParkinglog : parkinglogListOld) {
                if (!parkinglogListNew.contains(parkinglogListOldParkinglog)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Parkinglog " + parkinglogListOldParkinglog + " since its ticketId field is not nullable.");
                }
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            if (checkInByNew != null) {
                checkInByNew = em.getReference(checkInByNew.getClass(), checkInByNew.getStaffId());
                ticket.setCheckInBy(checkInByNew);
            }
            if (checkOutByNew != null) {
                checkOutByNew = em.getReference(checkOutByNew.getClass(), checkOutByNew.getStaffId());
                ticket.setCheckOutBy(checkOutByNew);
            }
            if (vehicleIdNew != null) {
                vehicleIdNew = em.getReference(vehicleIdNew.getClass(), vehicleIdNew.getVehicleId());
                ticket.setVehicleId(vehicleIdNew);
            }
            if (paymentNew != null) {
                paymentNew = em.getReference(paymentNew.getClass(), paymentNew.getPaymentId());
                ticket.setPayment(paymentNew);
            }
            List<Parkinglog> attachedParkinglogListNew = new ArrayList<Parkinglog>();
            for (Parkinglog parkinglogListNewParkinglogToAttach : parkinglogListNew) {
                parkinglogListNewParkinglogToAttach = em.getReference(parkinglogListNewParkinglogToAttach.getClass(), parkinglogListNewParkinglogToAttach.getLogId());
                attachedParkinglogListNew.add(parkinglogListNewParkinglogToAttach);
            }
            parkinglogListNew = attachedParkinglogListNew;
            ticket.setParkinglogList(parkinglogListNew);
            List<Refundexception> attachedRefundexceptionListNew = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionListNewRefundexceptionToAttach : refundexceptionListNew) {
                refundexceptionListNewRefundexceptionToAttach = em.getReference(refundexceptionListNewRefundexceptionToAttach.getClass(), refundexceptionListNewRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionListNew.add(refundexceptionListNewRefundexceptionToAttach);
            }
            refundexceptionListNew = attachedRefundexceptionListNew;
            ticket.setRefundexceptionList(refundexceptionListNew);
            ticket = em.merge(ticket);
            if (checkInByOld != null && !checkInByOld.equals(checkInByNew)) {
                checkInByOld.getTicketList().remove(ticket);
                checkInByOld = em.merge(checkInByOld);
            }
            if (checkInByNew != null && !checkInByNew.equals(checkInByOld)) {
                checkInByNew.getTicketList().add(ticket);
                checkInByNew = em.merge(checkInByNew);
            }
            if (checkOutByOld != null && !checkOutByOld.equals(checkOutByNew)) {
                checkOutByOld.getTicketList().remove(ticket);
                checkOutByOld = em.merge(checkOutByOld);
            }
            if (checkOutByNew != null && !checkOutByNew.equals(checkOutByOld)) {
                checkOutByNew.getTicketList().add(ticket);
                checkOutByNew = em.merge(checkOutByNew);
            }
            if (vehicleIdOld != null && !vehicleIdOld.equals(vehicleIdNew)) {
                vehicleIdOld.getTicketList().remove(ticket);
                vehicleIdOld = em.merge(vehicleIdOld);
            }
            if (vehicleIdNew != null && !vehicleIdNew.equals(vehicleIdOld)) {
                vehicleIdNew.getTicketList().add(ticket);
                vehicleIdNew = em.merge(vehicleIdNew);
            }
            if (paymentNew != null && !paymentNew.equals(paymentOld)) {
                Ticket oldTicketIdOfPayment = paymentNew.getTicketId();
                if (oldTicketIdOfPayment != null) {
                    oldTicketIdOfPayment.setPayment(null);
                    oldTicketIdOfPayment = em.merge(oldTicketIdOfPayment);
                }
                paymentNew.setTicketId(ticket);
                paymentNew = em.merge(paymentNew);
            }
            for (Parkinglog parkinglogListNewParkinglog : parkinglogListNew) {
                if (!parkinglogListOld.contains(parkinglogListNewParkinglog)) {
                    Ticket oldTicketIdOfParkinglogListNewParkinglog = parkinglogListNewParkinglog.getTicketId();
                    parkinglogListNewParkinglog.setTicketId(ticket);
                    parkinglogListNewParkinglog = em.merge(parkinglogListNewParkinglog);
                    if (oldTicketIdOfParkinglogListNewParkinglog != null && !oldTicketIdOfParkinglogListNewParkinglog.equals(ticket)) {
                        oldTicketIdOfParkinglogListNewParkinglog.getParkinglogList().remove(parkinglogListNewParkinglog);
                        oldTicketIdOfParkinglogListNewParkinglog = em.merge(oldTicketIdOfParkinglogListNewParkinglog);
                    }
                }
            }
            for (Refundexception refundexceptionListOldRefundexception : refundexceptionListOld) {
                if (!refundexceptionListNew.contains(refundexceptionListOldRefundexception)) {
                    refundexceptionListOldRefundexception.setTicketId(null);
                    refundexceptionListOldRefundexception = em.merge(refundexceptionListOldRefundexception);
                }
            }
            for (Refundexception refundexceptionListNewRefundexception : refundexceptionListNew) {
                if (!refundexceptionListOld.contains(refundexceptionListNewRefundexception)) {
                    Ticket oldTicketIdOfRefundexceptionListNewRefundexception = refundexceptionListNewRefundexception.getTicketId();
                    refundexceptionListNewRefundexception.setTicketId(ticket);
                    refundexceptionListNewRefundexception = em.merge(refundexceptionListNewRefundexception);
                    if (oldTicketIdOfRefundexceptionListNewRefundexception != null && !oldTicketIdOfRefundexceptionListNewRefundexception.equals(ticket)) {
                        oldTicketIdOfRefundexceptionListNewRefundexception.getRefundexceptionList().remove(refundexceptionListNewRefundexception);
                        oldTicketIdOfRefundexceptionListNewRefundexception = em.merge(oldTicketIdOfRefundexceptionListNewRefundexception);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = ticket.getTicketId();
                if (findTicket(id) == null) {
                    throw new NonexistentEntityException("The ticket with id " + id + " no longer exists.");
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
     * Deletes a Ticket matching the supplied ID from the repository.
     * Prevents deletion if critical dependents require this ticket.
     *
     * @param id the target ticket identifier
     * @throws IllegalOrphanException if foreign keys constrain deletion
     * @throws NonexistentEntityException if the ticket is missing
     */
    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Ticket ticket;
            try {
                ticket = em.getReference(Ticket.class, id);
                ticket.getTicketId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The ticket with id " + id + " no longer exists.", enfe);
            }
            List<String> illegalOrphanMessages = null;
            Payment paymentOrphanCheck = ticket.getPayment();
            if (paymentOrphanCheck != null) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Ticket (" + ticket + ") cannot be destroyed since the Payment " + paymentOrphanCheck + " in its payment field has a non-nullable ticketId field.");
            }
            List<Parkinglog> parkinglogListOrphanCheck = ticket.getParkinglogList();
            for (Parkinglog parkinglogListOrphanCheckParkinglog : parkinglogListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Ticket (" + ticket + ") cannot be destroyed since the Parkinglog " + parkinglogListOrphanCheckParkinglog + " in its parkinglogList field has a non-nullable ticketId field.");
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            Staff checkInBy = ticket.getCheckInBy();
            if (checkInBy != null) {
                checkInBy.getTicketList().remove(ticket);
                checkInBy = em.merge(checkInBy);
            }
            Staff checkOutBy = ticket.getCheckOutBy();
            if (checkOutBy != null) {
                checkOutBy.getTicketList().remove(ticket);
                checkOutBy = em.merge(checkOutBy);
            }
            Vehicle vehicleId = ticket.getVehicleId();
            if (vehicleId != null) {
                vehicleId.getTicketList().remove(ticket);
                vehicleId = em.merge(vehicleId);
            }
            List<Refundexception> refundexceptionList = ticket.getRefundexceptionList();
            for (Refundexception refundexceptionListRefundexception : refundexceptionList) {
                refundexceptionListRefundexception.setTicketId(null);
                refundexceptionListRefundexception = em.merge(refundexceptionListRefundexception);
            }
            em.remove(ticket);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Read Operations ───────────────────────── */

    /**
     * Grabs every Ticket entity from the persistence mechanism.
     *
     * @return the exhaustive list of tickets
     */
    public List<Ticket> findTicketEntities() {
        return findTicketEntities(true, -1, -1);
    }

    /**
     * Extracts a restricted window of Ticket entities.
     *
     * @param maxResults upper count limit
     * @param firstResult starting cursor coordinate
     * @return a subset list of tickets
     */
    public List<Ticket> findTicketEntities(int maxResults, int firstResult) {
        return findTicketEntities(false, maxResults, firstResult);
    }

    /**
     * Uses JPA CriteriaQuery to lookup Ticket objects applying conditional limits.
     *
     * @param all disregards limits if true
     * @param maxResults capacity cutoff
     * @param firstResult starting offset
     * @return resulting ticket records
     */
    private List<Ticket> findTicketEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Ticket.class));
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

    /**
     * Pulls one Ticket by querying its primary identifier.
     *
     * @param id target primary key
     * @return matched Ticket or null
     */
    public Ticket findTicket(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Ticket.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Counts the total amount of Tickets persisted.
     *
     * @return integer representation of total rows
     */
    public int getTicketCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Ticket> rt = cq.from(Ticket.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
    
    /* ── Tracking & QR Verification ───────────────────────── */

    /**
     * Retrieves the active vehicle tracking list for staff.
     * Evaluates {@link utils.SQLCommands#VEHICLE_TRACKING_ACTIVE_LIST}.
     * 
     * @return a List of Object arrays representing the selected columns.
     */
    public List<Object[]> getActiveVehicleTrackingList() {
        EntityManager em = getEntityManager();
        try {
            return em.createNativeQuery(constants.SQLCommands.VEHICLE_TRACKING_ACTIVE_LIST).getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Data Transfer Object for Ticket QR Details encapsulating barcode payload.
     */
    public static class TicketQrDetails {
        private int ticketId;
        private int bookingId;
        private String qrText;
        private String status;
        private String slot;
        private String customerName;
        private String licensePlate;
        private String targetTime;
        private String departureTime;
        private String ticketCode;
        private String areaCode;
        private String floorName;
        private String buildingName;

        public int getTicketId() { return ticketId; }
        public int getBookingId() { return bookingId; }
        public String getQrText() { return qrText; }
        public String getStatus() { return status; }
        public String getSlot() { return slot; }
        public String getCustomerName() { return customerName; }
        public String getLicensePlate() { return licensePlate; }
        public String getTargetTime() { return targetTime; }
        public String getDepartureTime() { return departureTime; }
        public String getTicketCode() { return ticketCode; }
        public String getAreaCode() { return areaCode; }
        public String getFloorName() { return floorName; }
        public String getBuildingName() { return buildingName; }
    }

    /**
     * Retrieves QR details for a ticket. The embedded token is derived
     * statically from the ticket's short code, so the same QR stays valid for
     * the entire stay and never needs to be refreshed.
     *
     * @param ticketId the ID of the ticket
     * @return TicketQrDetails if found, null otherwise
     */
    public TicketQrDetails getQrDetails(int ticketId) {
        EntityManager em = getEntityManager();
        try {
            List<Object[]> rows = em.createNativeQuery(
                    "SELECT t.ticket_id, b.booking_id, t.status, b.customer_name, b.license_plate, "
                    + "b.target_time, b.departure_time, s.slot_code, t.ticket_code, t.qr_code, "
                    + "a.area_code, COALESCE(f.name, f.floor_code, ''), COALESCE(bld.name, '') "
                    + "FROM dbo.Ticket t "
                    + "JOIN dbo.Booking b ON t.booking_id = b.booking_id OR t.note = ? + CAST(b.booking_id AS varchar(20)) "
                    + "JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id "
                    + "JOIN dbo.Parking_area a ON s.area_id = a.area_id "
                    + "LEFT JOIN dbo.Floor f ON a.floor_id = f.floor_id "
                    + "LEFT JOIN dbo.Building bld ON f.building_id = bld.building_id "
                    + "WHERE t.ticket_id = ?")
                    .setParameter(1, "BOOKING_ID=")
                    .setParameter(2, ticketId)
                    .getResultList();
            if (rows.isEmpty()) {
                return null;
            }
            Object[] rs = rows.get(0);
            TicketQrDetails details = new TicketQrDetails();
            details.ticketId = toInt(rs[0]);
            details.bookingId = toInt(rs[1]);
            details.status = string(rs[2]);
            details.customerName = string(rs[3]);
            details.licensePlate = string(rs[4]);
            details.targetTime = rs[5] != null ? rs[5].toString() : null;
            details.departureTime = rs[6] != null ? rs[6].toString() : null;
            details.slot = string(rs[7]);
            details.ticketCode = string(rs[8]);
            details.areaCode = string(rs[10]);
            details.floorName = string(rs[11]);
            details.buildingName = string(rs[12]);
            String derivedToken = QRUtils.deriveToken(details.ticketCode);
            details.qrText = derivedToken.isEmpty()
                    ? string(rs[9])
                    : QRUtils.buildQrText(ticketId, derivedToken);
            return details;
        } finally {
            em.close();
        }
    }

    /**
     * Returns the ticket id that matches a short code and guest claim token,
     * or {@code null} when the pair is invalid.
     */
    public Integer findTicketIdByCodeAndClaim(String ticketCode, String claimToken) {
        if (ticketCode == null || claimToken == null) return null;
        EntityManager em = getEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT t.ticket_id FROM dbo.Ticket t "
                    + "WHERE t.ticket_code = ? AND t.guest_claim_token = ?")
                    .setParameter(1, ticketCode.trim().toUpperCase())
                    .setParameter(2, claimToken.trim())
                    .setMaxResults(1)
                    .getResultList();
            return rows.isEmpty() ? null : toInt(rows.get(0));
        } finally {
            em.close();
        }
    }

    /**
     * Returns QR details for the latest ticket of an account-owned booking.
     */
    public TicketQrDetails getAccountTicketQr(int bookingId) {
        EntityManager em = getEntityManager();
        try {
            List rows = em.createNativeQuery(
                    "SELECT TOP 1 t.ticket_id FROM dbo.Ticket t WHERE t.booking_id = ? ORDER BY t.ticket_id DESC")
                    .setParameter(1, bookingId)
                    .getResultList();
            if (rows.isEmpty()) return null;
            return getQrDetails(toInt(rows.get(0)));
        } finally {
            em.close();
        }
    }

    /**
     * Processes a QR scan event.
     * Delegates internally to the legacy ticket implementation while exposing a
     * JPA-controller-owned result type to servlet controllers.
     *
     * @param ticketId incoming parsed ticket id
     * @param token incoming parsed token
     * @param staffId scanning operator
     * @param observedPlate plate number seen by camera
     * @param observedSlot stall observed
     * @param observedVehicleType vehicle configuration classification
     * @param scanDecision decision branch variable
     * @return scan result evaluating action
     * @throws Exception mapping errors evaluating legacy module
     */
    public ScanResult processQrScan(int ticketId, String token, int staffId,
            String observedPlate, String observedSlot, String observedVehicleType, String scanDecision) {
        return processQrScanInternal(ticketId, token, staffId, observedPlate, observedSlot,
                observedVehicleType, scanDecision, false);
    }

    /**
     * Uses the same checkout engine as a QR scan without requiring a customer
     * QR token. This endpoint is only called after staff authorization.
     */
    public ScanResult processBookingCheckout(int bookingId, int staffId, String scanDecision) {
        EntityManager lookup = getEntityManager();
        Integer ticketId = null;
        try {
            List<Integer> ticketIds = lookup.createQuery(
                    "SELECT t.ticketId FROM Ticket t WHERE t.bookingId = :bookingId ORDER BY t.ticketId DESC",
                    Integer.class)
                    .setParameter("bookingId", Integer.valueOf(bookingId))
                    .setMaxResults(1)
                    .getResultList();
            if (!ticketIds.isEmpty()) ticketId = ticketIds.get(0);
        } finally {
            lookup.close();
        }
        if (ticketId == null) {
            ScanResult result = ScanResult.error(404, "TICKET_NOT_FOUND",
                    "No ticket exists for this booking", 0);
            result.bookingId = bookingId;
            return result;
        }
        return processQrScanInternal(ticketId.intValue(), null, staffId,
                null, null, null, scanDecision, true);
    }

    private ScanResult processQrScanInternal(int ticketId, String token, int staffId,
            String observedPlate, String observedSlot, String observedVehicleType,
            String scanDecision, boolean trustedStaffCheckout) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();

            String sql = "SELECT t.ticket_id, b.booking_id, t.qr_code, t.ticket_code, t.entry_time, t.check_out_time AS exit_time, "
                    + "t.status AS ticket_status, b.slot_id, b.status AS booking_status, "
                    + "b.payment_method AS booking_payment_method, b.vehicle_type_id, b.target_time, b.departure_time, "
                    + "b.license_plate, b.customer_name, "
                    + "s.slot_code, s.slot_type, s.status AS slot_status, vt.type_name AS booked_vehicle_type, "
                    + "GETDATE() AS database_now, "
                    + "CASE WHEN EXISTS (SELECT 1 FROM dbo.Payment p "
                    + "WHERE p.ticket_id = t.ticket_id "
                    + "AND LOWER(LTRIM(RTRIM(p.status))) IN ('paid', 'success', 'completed', 'verified')) "
                    + "THEN 1 ELSE 0 END AS is_paid, "
                    + "COALESCE((SELECT TOP 1 p.final_amount FROM dbo.Payment p WHERE p.ticket_id=t.ticket_id "
                    + "AND LOWER(LTRIM(RTRIM(p.status))) IN ('paid','success','completed','verified') "
                    + "ORDER BY p.payment_time DESC, p.payment_id DESC), 0) AS settled_amount, "
                    + "t.monthly_pass_id, b.customer_id, b.customer_email "
                    + "FROM dbo.Ticket t WITH (UPDLOCK, ROWLOCK) "
                    + "JOIN dbo.Booking b ON t.booking_id = b.booking_id OR t.note = ? + CAST(b.booking_id AS varchar(20)) "
                    + "JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id "
                    + "JOIN dbo.Vehicle_type vt ON b.vehicle_type_id = vt.vehicle_type_id "
                    + "WHERE t.ticket_id = ?";

            List<Object[]> rows = em.createNativeQuery(sql)
                    .setParameter(1, "BOOKING_ID=")
                    .setParameter(2, ticketId)
                    .getResultList();
            if (rows.isEmpty()) {
                em.getTransaction().rollback();
                return ScanResult.error(404, "TICKET_NOT_FOUND", "Ticket does not exist", ticketId);
            }
            Object[] row = rows.get(0);

            int bookingId = toInt(row[1]);
            int slotId = toInt(row[7]);
            String ticketCode = string(row[3]);
            String ticketStatus = string(row[6]);
            String bookingStatus = string(row[8]);
            String paymentMethod = string(row[9]);
            String slotStatus = string(row[17]);
            String slotCode = string(row[15]);
            String slotType = string(row[16]);
            String expectedPlate = string(row[13]);
            String bookedVehicleType = string(row[18]);
            String customerName = string(row[14]);
            java.sql.Timestamp entryTimestamp = (java.sql.Timestamp) row[4];
            boolean hasEntry = entryTimestamp != null;
            java.sql.Timestamp exitTimestamp = (java.sql.Timestamp) row[5];
            boolean hasExit = exitTimestamp != null;
            boolean isPaid = toInt(row[20]) == 1;
            BigDecimal settledAmount = row[21] != null ? new BigDecimal(row[21].toString()) : BigDecimal.ZERO;
            int vehicleTypeId = toInt(row[10]);
            java.sql.Timestamp targetTimestamp = (java.sql.Timestamp) row[11];
            java.sql.Timestamp departureTimestamp = (java.sql.Timestamp) row[12];
            java.sql.Timestamp databaseNow = (java.sql.Timestamp) row[19];
            Integer customerId = row[23] == null ? null : Integer.valueOf(toInt(row[23]));
            String customerEmail = string(row[24]);

            boolean firstScan = "ACTIVE".equalsIgnoreCase(ticketStatus);
            int graceMinutes = 30;
            int earlyCheckInMinutes = 30;
            utils.ParkingExceptionPolicy.ArrivalDecision arrival = null;

            // A customer who is too early for check-in should get EARLY_ARRIVAL
            // even when their static QR token does not match. This only reports
            // state (no DB mutation), so it is safe to run before token validation.
            if (firstScan) {
                try {
                    graceMinutes = Integer.parseInt(JpaFactory.getSystemConfigController().getValue("GRACE_PERIOD_MINUTES"));
                    // Single source of truth for the early check-in window:
                    // read the key the admin System Config page edits directly.
                    String earlyCfg = JpaFactory.getSystemConfigController().getValue("EARLY_CHECK_IN_MINUTES");
                    if (earlyCfg != null && !earlyCfg.trim().isEmpty()) {
                        earlyCheckInMinutes = Math.max(0, Integer.parseInt(earlyCfg.trim()));
                    }
                } catch (Exception ignored) {}
                arrival = utils.ParkingExceptionPolicy.evaluateArrival(
                        databaseNow != null ? databaseNow.toLocalDateTime() : java.time.LocalDateTime.now(),
                        targetTimestamp != null ? targetTimestamp.toLocalDateTime() : null,
                        earlyCheckInMinutes, graceMinutes);
                if (arrival == utils.ParkingExceptionPolicy.ArrivalDecision.TOO_EARLY) {
                    em.getTransaction().rollback();
                    return ScanResult.error(409, "EARLY_ARRIVAL",
                            "Check-in opens " + earlyCheckInMinutes
                            + " minutes before the booked arrival time.", ticketId);
                }
            }

            // The QR token is static: derived deterministically from the stored
            // ticket code, so the same QR stays valid for the entire stay.
            if (!trustedStaffCheckout && (token == null
                    || !QRUtils.deriveToken(ticketCode).equals(token))) {
                em.getTransaction().rollback();
                return ScanResult.error(403, "TOKEN_MISMATCH", "Invalid QR token", ticketId);
            }
            boolean isMonthlyPass = row.length > 22 && row[22] != null;
            String normalizedDecision = scanDecision != null ? scanDecision.trim().toLowerCase() : "";
            boolean decisionPaid = "paid".equals(normalizedDecision);
            boolean decisionUnpaid = "unpaid".equals(normalizedDecision);
            boolean decisionRefuse = "refuse".equals(normalizedDecision) || "refused".equals(normalizedDecision);
            if (decisionRefuse) {
                em.getTransaction().rollback();
                EntityManager logEm = getEntityManager();
                try {
                    logEm.getTransaction().begin();
                    logEm.createNativeQuery(
                            "INSERT INTO dbo.Parking_log (ticket_id, staff_id, action, action_time, note) "
                            + "VALUES (?, ?, 'FACE_MISMATCH_REFUSED', SYSDATETIME(), ?)")
                            .setParameter(1, ticketId)
                            .setParameter(2, staffId)
                            .setParameter(3, "Attendant refused checkout: Driver face does not match check-in photo.")
                            .executeUpdate();
                    logEm.getTransaction().commit();
                } catch (Exception logEx) {
                    // ignore log write failures
                } finally {
                    logEm.close();
                }
                return ScanResult.error(400, "CHECKOUT_REFUSED", "ATTENTION: Checkout refused due to face mismatch.", ticketId);
            }
            if (isExpired(bookingStatus)) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "BOOKING_EXPIRED",
                        "Booking has expired; create a walk-in ticket and assign another available slot", ticketId);
            }
            if (isCancelled(bookingStatus) || isCancelled(ticketStatus)) {
                em.getTransaction().rollback();
                return ScanResult.error(409, isCancelled(bookingStatus) ? "BOOKING_CANCELLED" : "TICKET_CANCELLED",
                        isCancelled(bookingStatus) ? "Booking is cancelled" : "Ticket is cancelled", ticketId);
            }
            if (isFinished(bookingStatus) || hasExit || "CHECKED_OUT".equalsIgnoreCase(ticketStatus)) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "ALREADY_CHECKED_OUT", "Booking/ticket has been checked out", ticketId);
            }

            if (trustedStaffCheckout && firstScan) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "INVALID_TICKET_STATE",
                        "Ticket has not been checked in", ticketId);
            }

            if (firstScan) {
                // Check blacklist on check-in entry scan
                Number blMatch = (Number) em.createNativeQuery(
                        "SELECT COUNT(1) FROM dbo.Blacklist WHERE "
                        + "(license_plate_normalized IS NOT NULL AND license_plate_normalized = "
                        + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(CAST(? AS varchar(20)))), '-', ''), ' ', ''), '.', '')))")
                        .setParameter(1, expectedPlate)
                        .getSingleResult();
                if (blMatch != null && blMatch.longValue() > 0L) {
                    em.getTransaction().rollback();
                    return ScanResult.error(403, "BLACKLISTED_VEHICLE",
                            "Vehicle plate " + expectedPlate + " is blacklisted; entry denied", ticketId);
                }

                String checkInMessage = "Check-in successful";
                if (arrival == utils.ParkingExceptionPolicy.ArrivalDecision.NO_SHOW) {
                    boolean bookingWindowEnded = departureTimestamp != null && databaseNow != null
                            && databaseNow.after(departureTimestamp);
                    em.createNativeQuery("UPDATE dbo.Booking SET status='expired',cancellation_reason=? WHERE booking_id=? AND LOWER(LTRIM(RTRIM(status)))='active'")
                            .setParameter(1, bookingWindowEnded ? "Booking window ended" : "No-show: " + graceMinutes + "min holding period")
                            .setParameter(2, bookingId).executeUpdate();
                    em.createNativeQuery("UPDATE dbo.Ticket SET status='CANCELLED' WHERE ticket_id=? AND LOWER(LTRIM(RTRIM(status)))='active'")
                            .setParameter(1, ticketId).executeUpdate();
                    em.createNativeQuery("UPDATE dbo.Parking_slot SET status='Empty' WHERE slot_id=? AND LOWER(LTRIM(RTRIM(status)))='reserved'")
                            .setParameter(1, slotId).executeUpdate();
                    em.getTransaction().commit();
                    evictTicketAndBookingCaches(ticketId, bookingId);
                    return ScanResult.error(409, bookingWindowEnded ? "BOOKING_WINDOW_ENDED" : "LATE_NO_SHOW",
                            bookingWindowEnded ? "Booking has ended" : "Booking expired after " + graceMinutes + "min", ticketId);
                }
                if (!"active".equalsIgnoreCase(bookingStatus)) {
                    em.getTransaction().rollback();
                    return ScanResult.error(409, "BOOKING_NOT_ACTIVE", "Booking is not active", ticketId);
                }
                String actualVehicleType = observedVehicleType != null ? observedVehicleType.trim() : "";
                if (!utils.ParkingExceptionPolicy.slotFitsVehicle(slotType,
                        actualVehicleType.isEmpty() ? bookedVehicleType : actualVehicleType)) {
                    em.getTransaction().rollback();
                    return ScanResult.error(409, "WRONG_VEHICLE_SIZE", "Vehicle type incompatible with slot", ticketId);
                }
                if (!isAvailableForCheckIn(slotStatus)) {
                    Object[] alt = findAlternativeSlot(em, bookingId,
                            actualVehicleType.isEmpty() ? bookedVehicleType : actualVehicleType,
                            targetTimestamp, departureTimestamp);
                    if (alt == null) {
                        em.getTransaction().rollback();
                        return ScanResult.error(409, "LATE_EXIT_SLOT_OVERLAP", "Previous vehicle hasn't left; no alternative slot", ticketId);
                    }
                    updateBookingAssignment(em, bookingId, toInt(alt[0]), null);
                    checkInMessage = "Check-in successful; slot " + slotCode + " replaced by " + string(alt[1]);
                    slotId = toInt(alt[0]);
                    slotCode = string(alt[1]);
                    slotType = string(alt[2]);
                    slotStatus = "Empty";
                }
                // Slot mismatch check
                String actualSlot = observedSlot != null ? observedSlot.trim() : "";
                boolean slotMismatch = !actualSlot.isEmpty() && !actualSlot.equalsIgnoreCase(slotCode);
                if (slotMismatch) {
                    checkInMessage = "WARNING: Vehicle directed to " + actualSlot
                            + " but booking is assigned " + slotCode
                            + ". Recorded in tracking log.";
                }

                int slotRows = em.createNativeQuery(
                        "UPDATE dbo.Parking_slot SET status='Occupied' WHERE slot_id=? AND LOWER(LTRIM(RTRIM(status))) IN ('reserved','empty')")
                        .setParameter(1, slotId).executeUpdate();
                if (slotRows == 0) {
                    em.getTransaction().rollback();
                    return ScanResult.error(409, "SLOT_UNAVAILABLE", "Slot unavailable for check-in", ticketId);
                }
                int ticketRows = em.createNativeQuery(
                        "UPDATE dbo.Ticket SET entry_time=GETDATE(),status='CHECKED_IN',check_in_by=? WHERE ticket_id=? AND LOWER(LTRIM(RTRIM(status)))='active'")
                        .setParameter(1, staffId).setParameter(2, ticketId).executeUpdate();
                if (ticketRows == 0) {
                    em.getTransaction().rollback();
                    return ScanResult.error(409, "INVALID_TICKET_STATE", "Ticket cannot be checked in", ticketId);
                }
                int bookingRows = em.createNativeQuery(
                        "UPDATE dbo.Booking SET status='occupied' WHERE booking_id=? AND LOWER(LTRIM(RTRIM(status)))='active'")
                        .setParameter(1, bookingId).executeUpdate();
                if (bookingRows == 0) {
                    em.getTransaction().rollback();
                    return ScanResult.error(409, "BOOKING_NOT_ACTIVE", "Booking is not active", ticketId);
                }
                if (slotMismatch) {
                    insertParkingLog(em, ticketId, staffId, "SLOT_MISMATCH", "Directed to: " + actualSlot + " | Booked: " + slotCode);
                }
                insertParkingLog(em, ticketId, staffId, "CHECK_IN");
                ScanResult result = loadScanResult(em, ticketId, "CHECK_IN", checkInMessage);
                if (result == null) {
                    result = ScanResult.success("CHECK_IN", checkInMessage, ticketId, slotCode);
                }
                if (slotMismatch) {
                    result.slotMismatch = true;
                    result.actualSlot = actualSlot;
                }
                em.getTransaction().commit();
                evictTicketAndBookingCaches(ticketId, bookingId);
                return result;
            }

            // --- CHECK_OUT flow ---
            if (!hasEntry && !"CHECKED_IN".equalsIgnoreCase(ticketStatus)) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "INVALID_TICKET_STATE", "Ticket has not been checked in", ticketId);
            }
            if (!"occupied".equalsIgnoreCase(bookingStatus)) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "BOOKING_NOT_OCCUPIED", "Booking is not occupied", ticketId);
            }

            java.sql.Timestamp checkoutAt = new java.sql.Timestamp(System.currentTimeMillis());
            boolean nextBookingExists = hasNextBooking(em, bookingId, slotId, targetTimestamp);
            PricingrulesJpaController.FeeBreakdown checkoutFee;
            OverstayDebt unpaidDebt = null;
            String checkoutPaymentMethod = paymentMethod;

            if (isMonthlyPass) {
                // Monthly pass: the pass was already purchased, so checkout is
                // free and no overstay policy applies (price = 0).
                checkoutFee = new PricingrulesJpaController.FeeBreakdown();
                checkoutFee.finalAmount = java.math.BigDecimal.ZERO;
                checkoutFee.overdueFee = java.math.BigDecimal.ZERO;
            } else {
                checkoutFee = calculateCheckoutFee(em, ticketId,
                        vehicleTypeId, entryTimestamp, checkoutAt,
                        nextBookingExists ? departureTimestamp : null);
                if (isPaid && settledAmount.compareTo(checkoutFee.finalAmount) < 0) {
                    isPaid = false;
                }

                java.math.BigDecimal remainingDue = checkoutFee.finalAmount.subtract(settledAmount);
                if (remainingDue.signum() < 0) remainingDue = java.math.BigDecimal.ZERO;
                if (remainingDue.signum() == 0) isPaid = true;

                if (!isPaid && !decisionPaid && !decisionUnpaid) {
                    em.getTransaction().rollback();
                    return buildPaymentRequiredResult(ticketId, bookingId, slotCode, targetTimestamp,
                            entryTimestamp, checkoutAt, checkoutFee, remainingDue, settledAmount, customerName,
                            expectedPlate, bookedVehicleType, ticketStatus, customerId, paymentMethod);
                }
                if (!isPaid && decisionPaid) {
                    // A VNPay booking was already settled online; keep its
                    // payment method instead of relabelling the balance as cash.
                    checkoutPaymentMethod = utils.ParkingExceptionPolicy.isVnpayMethod(paymentMethod)
                            ? "VNPay" : "Cash";
                    markManualPaymentReceived(em, ticketId, remainingDue, staffId, checkoutPaymentMethod);
                    isPaid = true;
                }
                if (!isPaid && decisionUnpaid) {
                    if (!OverstayDebtPolicy.canCreateCashDebt(remainingDue)) {
                        em.getTransaction().rollback();
                        return buildPaymentRequiredResult(ticketId, bookingId, slotCode,
                                targetTimestamp, entryTimestamp, checkoutAt, checkoutFee, remainingDue,
                                settledAmount, customerName, expectedPlate, bookedVehicleType,
                                ticketStatus, customerId, paymentMethod);
                    }
                    checkoutPaymentMethod = "Cash";
                    unpaidDebt = createCashDebtAndBlacklist(em, bookingId, ticketId, customerId,
                            customerName, customerEmail, expectedPlate, remainingDue, checkoutAt, staffId);
                }
                if (isPaid && !trustedStaffCheckout
                        && utils.ParkingExceptionPolicy.isVnpayMethod(paymentMethod)
                        && !decisionPaid && !decisionUnpaid) {
                    // The booking was already settled online, so no payment is due.
                    // Still pause the checkout so the attendant verifies the driver's
                    // face against the check-in photo before the barrier opens.
                    em.getTransaction().rollback();
                    return buildFaceVerifyRequiredResult(ticketId, bookingId, slotCode, targetTimestamp,
                            entryTimestamp, checkoutAt, checkoutFee, java.math.BigDecimal.ZERO, settledAmount,
                            customerName, expectedPlate, bookedVehicleType, ticketStatus, customerId,
                            paymentMethod, false);
                }
            }

            if (isMonthlyPass && !trustedStaffCheckout && !decisionPaid && !decisionUnpaid) {
                // No payment is due for a monthly pass, but the attendant must
                // still verify the driver's face against the check-in photo
                // before the barrier opens.
                em.getTransaction().rollback();
                return buildFaceVerifyRequiredResult(ticketId, bookingId, slotCode, targetTimestamp,
                        entryTimestamp, checkoutAt, checkoutFee, java.math.BigDecimal.ZERO,
                        java.math.BigDecimal.ZERO, customerName, expectedPlate, bookedVehicleType,
                        ticketStatus, customerId, paymentMethod, true);
            }

            int checkoutRows = em.createNativeQuery(
                    "UPDATE dbo.Ticket SET check_out_time=?,status='CHECKED_OUT',check_out_by=? WHERE ticket_id=? AND check_out_time IS NULL")
                    .setParameter(1, checkoutAt).setParameter(2, staffId).setParameter(3, ticketId).executeUpdate();
            if (checkoutRows == 0) {
                em.getTransaction().rollback();
                return ScanResult.error(409, "ALREADY_CHECKED_OUT", "Ticket has been checked out", ticketId);
            }
            if (!isMonthlyPass) {
                checkoutFee = applyCheckoutPayment(em, ticketId, vehicleTypeId, entryTimestamp, checkoutAt,
                        departureTimestamp, checkoutPaymentMethod, isPaid);
            }

            int overstayMinutes = !isMonthlyPass && departureTimestamp != null && checkoutAt.after(departureTimestamp)
                    ? (int) Math.max(0L, (checkoutAt.getTime() - departureTimestamp.getTime()) / 60000L) : 0;
            em.createNativeQuery("UPDATE dbo.Parking_slot SET status=? WHERE slot_id=?")
                    .setParameter(1, nextBookingExists ? "Reserved" : "Empty").setParameter(2, slotId).executeUpdate();
            em.createNativeQuery("UPDATE dbo.Booking SET status='completed',overstay_minutes=?,overstay_penalty=? WHERE booking_id=?")
                    .setParameter(1, overstayMinutes)
                    .setParameter(2, checkoutFee != null && checkoutFee.overdueFee != null ? checkoutFee.overdueFee : java.math.BigDecimal.ZERO)
                    .setParameter(3, bookingId).executeUpdate();

            insertParkingLog(em, ticketId, staffId, "CHECK_OUT");
            ScanResult result = loadScanResult(em, ticketId, "CHECK_OUT", "Check-out successful");
            if (result == null) {
                result = ScanResult.success("CHECK_OUT", "Check-out successful", ticketId, slotCode);
                result.bookingId = bookingId;
            }
            if (result != null && checkoutFee != null && checkoutFee.overdueFee != null && checkoutFee.overdueFee.signum() > 0) {
                result.message = "Overstay conflict penalty: " + checkoutFee.overdueFee.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " VND";
            }
            if (result != null) {
                result.accountCustomer = customerId != null;
                result.parkingFee = checkoutFee != null ? checkoutFee.finalAmount : java.math.BigDecimal.ZERO;
                result.overdueFee = checkoutFee != null ? checkoutFee.overdueFee : java.math.BigDecimal.ZERO;
                result.overstayMinutes = overstayMinutes;
                result.nextBookingExists = nextBookingExists;
                java.math.BigDecimal creditAmount = settledAmount.subtract(checkoutFee != null ? checkoutFee.finalAmount : java.math.BigDecimal.ZERO).max(java.math.BigDecimal.ZERO);
                result.creditAmount = creditAmount;
                result.refundAmount = creditAmount;
                if (unpaidDebt != null) {
                    result.debtCreated = true;
                    result.debtId = unpaidDebt.getOverstayDebtId();
                    result.dueAt = formatDateTime(unpaidDebt.getDueAt());
                    result.debtAmount = unpaidDebt.getAmount();
                    result.message = "Checkout completed; unpaid balance was added to financial blacklist";
                }
            }
            em.getTransaction().commit();
            evictTicketAndBookingCaches(ticketId, bookingId);
            return result;
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) em.getTransaction().rollback();
            throw ex;
        } finally {
            em.close();
        }
    }

    private ScanResult loadScanResult(EntityManager em, int ticketId, String action, String message) {
        String sql = "SELECT t.ticket_id, b.booking_id, t.entry_time, t.check_out_time AS exit_time, t.status, "
                + "b.customer_name, b.license_plate, b.target_time, "
                + "v.type_name, s.slot_code "
                + "FROM dbo.Ticket t "
                + "JOIN dbo.Booking b ON t.booking_id = b.booking_id OR t.note = ? + CAST(b.booking_id AS varchar(20)) "
                + "JOIN dbo.Parking_slot s ON b.slot_id = s.slot_id "
                + "JOIN dbo.Vehicle_type v ON b.vehicle_type_id = v.vehicle_type_id "
                + "WHERE t.ticket_id = ?";
        List<Object[]> rows = em.createNativeQuery(sql)
                .setParameter(1, "BOOKING_ID=").setParameter(2, ticketId).getResultList();
        if (rows.isEmpty()) return null;
        Object[] row = rows.get(0);
        ScanResult result = ScanResult.success(action, message, toInt(row[0]), string(row[9]));
        result.bookingId = toInt(row[1]);
        result.customerName = string(row[5]);
        result.licensePlate = string(row[6]);
        result.vehicleType = string(row[8]);
        result.targetTime = string(row[7]);
        result.entryTime = string(row[2]);
        result.exitTime = string(row[3]);
        result.status = string(row[4]);
        return result;
    }

    private OverstayDebt createCashDebtAndBlacklist(EntityManager em, int bookingId, int ticketId,
            Integer customerId, String customerName, String customerEmail, String licensePlate,
            BigDecimal amount, java.sql.Timestamp checkoutAt, int staffId) {
        List<OverstayDebt> existing = em.createQuery(
                "SELECT d FROM OverstayDebt d WHERE d.bookingId = :bookingId",
                OverstayDebt.class)
                .setParameter("bookingId", Integer.valueOf(bookingId))
                .setMaxResults(1)
                .getResultList();
        if (!existing.isEmpty()) {
            OverstayDebt debt = existing.get(0);
            if ("PENDING".equalsIgnoreCase(debt.getStatus())
                    || "BLACKLISTED".equalsIgnoreCase(debt.getStatus())) {
                ensureFinancialBlacklist(em, debt, bookingId, staffId);
                return debt;
            }
            throw new IllegalStateException("This booking already has a settled overstay debt.");
        }

        OverstayDebt debt = new OverstayDebt();
        debt.setBookingId(Integer.valueOf(bookingId));
        debt.setTicketId(Integer.valueOf(ticketId));
        debt.setCustomerId(customerId);
        debt.setCustomerName(customerName == null || customerName.trim().isEmpty()
                ? "Customer" : customerName.trim());
        debt.setCustomerEmail(BlacklistJpaController.normalizeEmail(customerEmail));
        debt.setLicensePlate(BlacklistJpaController.normalizePlate(licensePlate));
        BigDecimal finalAmount = amount;
        if (finalAmount != null && finalAmount.compareTo(BigDecimal.ZERO) > 0 && finalAmount.compareTo(new BigDecimal("10000")) < 0) {
            finalAmount = new BigDecimal("10000");
        }
        debt.setAmount(finalAmount);
        debt.setDueAt(new java.util.Date(checkoutAt.getTime()));
        debt.setStatus("BLACKLISTED");
        debt.setCreatedAt(new java.util.Date(checkoutAt.getTime()));
        em.persist(debt);
        em.flush();
        ensureFinancialBlacklist(em, debt, bookingId, staffId);
        return debt;
    }

    private void ensureFinancialBlacklist(EntityManager em, OverstayDebt debt,
            int bookingId, int staffId) {
        List existing = em.createNativeQuery(
                "SELECT TOP 1 blacklist_id FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) "
                + "WHERE entry_type='FINANCIAL' AND source_debt_id=?")
                .setParameter(1, debt.getOverstayDebtId())
                .getResultList();
        int blacklistId;
        if (!existing.isEmpty()) {
            blacklistId = toInt(existing.get(0));
        } else {
            Object inserted = em.createNativeQuery(
                    "INSERT INTO dbo.Blacklist (customer_name, email, license_plate, reason, "
                    + "entry_type, source_debt_id, created_by_staff_id, updated_by_staff_id) "
                    + "OUTPUT INSERTED.blacklist_id VALUES (?, ?, ?, ?, 'FINANCIAL', ?, NULL, NULL)")
                    .setParameter(1, debt.getCustomerName())
                    .setParameter(2, debt.getCustomerEmail())
                    .setParameter(3, debt.getLicensePlate())
                    .setParameter(4, OverstayDebtPolicy.blacklistReason(debt.getAmount(), Integer.valueOf(bookingId)))
                    .setParameter(5, debt.getOverstayDebtId())
                    .getSingleResult();
            blacklistId = toInt(inserted);
            em.createNativeQuery(
                    "INSERT INTO dbo.Audit_log (staff_id, action, target_type, target_id, detail, created_at) "
                    + "VALUES (?, 'BLACKLIST_FINANCIAL_CREATED', 'Blacklist', ?, ?, SYSDATETIME())")
                    .setParameter(1, staffId)
                    .setParameter(2, String.valueOf(blacklistId))
                    .setParameter(3, "source_debt_id=" + debt.getOverstayDebtId()
                            + "; booking_id=" + bookingId)
                    .executeUpdate();
        }
        debt.setBlacklistId(Integer.valueOf(blacklistId));
        debt.setStatus("BLACKLISTED");
        em.flush();
    }

    private String formatDateTime(java.util.Date value) {
        if (value == null) return "";
        return new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX").format(value);
    }

    private ScanResult buildPaymentRequiredResult(int ticketId, int bookingId, String slotCode,
            java.sql.Timestamp targetTimestamp, java.sql.Timestamp entryTimestamp, java.sql.Timestamp checkoutAt,
            PricingrulesJpaController.FeeBreakdown fee, java.math.BigDecimal remainingDue, java.math.BigDecimal settledAmount,
            String customerName, String licensePlate, String vehicleType, String ticketStatus,
            Integer customerId, String paymentMethod) {
        java.math.BigDecimal finalAmount = fee != null && fee.finalAmount != null ? fee.finalAmount : java.math.BigDecimal.ZERO;
        java.math.BigDecimal overdueAmount = fee != null && fee.overdueFee != null ? fee.overdueFee : java.math.BigDecimal.ZERO;
        String feeMsg;
        if (settledAmount != null && settledAmount.signum() > 0) {
            feeMsg = "Payment required at checkout. Remaining due: " + remainingDue.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " VND"
                    + " (Total: " + finalAmount.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " VND, Pre-paid: " + settledAmount.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " VND)";
        } else {
            feeMsg = "Payment required at checkout. Parking fee: " + finalAmount.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " VND"
                    + (overdueAmount.signum() > 0 ? ", overdue: " + overdueAmount.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " VND" : "");
        }
        ScanResult result = ScanResult.error(402, "PAYMENT_REQUIRED", feeMsg, ticketId);
        result.action = "PAYMENT_REQUIRED";
        result.bookingId = bookingId;
        result.slot = slotCode;
        result.customerName = customerName;
        result.licensePlate = licensePlate;
        result.vehicleType = vehicleType;
        result.targetTime = targetTimestamp != null ? targetTimestamp.toString() : "";
        result.entryTime = entryTimestamp != null ? entryTimestamp.toString() : "";
        result.exitTime = checkoutAt != null ? checkoutAt.toString() : "";
        result.status = ticketStatus;
        result.parkingFee = remainingDue != null ? remainingDue : finalAmount;
        result.overdueFee = overdueAmount;
        result.accountCustomer = customerId != null;
        result.paymentMethod = paymentMethod;
        return result;
    }

    private ScanResult buildFaceVerifyRequiredResult(int ticketId, int bookingId, String slotCode,
            java.sql.Timestamp targetTimestamp, java.sql.Timestamp entryTimestamp, java.sql.Timestamp checkoutAt,
            PricingrulesJpaController.FeeBreakdown fee, java.math.BigDecimal remainingDue, java.math.BigDecimal settledAmount,
            String customerName, String licensePlate, String vehicleType, String ticketStatus,
            Integer customerId, String paymentMethod, boolean monthlyPass) {
        ScanResult result = buildPaymentRequiredResult(ticketId, bookingId, slotCode,
                targetTimestamp, entryTimestamp, checkoutAt, fee, remainingDue, settledAmount,
                customerName, licensePlate, vehicleType, ticketStatus, customerId, paymentMethod);
        result.errorCode = "FACE_VERIFY_REQUIRED";
        result.action = "FACE_VERIFY_REQUIRED";
        result.monthlyPass = monthlyPass;
        result.message = monthlyPass
                ? "Monthly pass booking - no payment due. Verify the customer face before opening the barrier, then Continue checkout or Refuse Mismatch."
                : "VNPay booking settled online. Verify the customer face before opening the barrier, then Continue checkout or Refuse Mismatch.";
        return result;
    }

    private boolean hasNextBooking(EntityManager em, int bookingId, int slotId, java.sql.Timestamp targetTimestamp) {
        if (targetTimestamp == null) return false;
        List rows = em.createNativeQuery(
                "SELECT 1 FROM dbo.Booking WHERE booking_id <> ? AND slot_id = ? "
                        + "AND LOWER(LTRIM(RTRIM(status))) = 'active' "
                        + "AND target_time >= GETDATE() AND target_time <= DATEADD(minute, 30, GETDATE())")
                .setParameter(1, bookingId).setParameter(2, slotId)
                .setMaxResults(1).getResultList();
        return !rows.isEmpty();
    }

    private void insertParkingLog(EntityManager em, int ticketId, int staffId, String event) {
        em.createNativeQuery("INSERT INTO dbo.Parking_log (ticket_id, staff_id, action, action_time) VALUES (?,?,?,SYSDATETIME())")
                .setParameter(1, ticketId).setParameter(2, staffId).setParameter(3, event).executeUpdate();
    }

    private void insertParkingLog(EntityManager em, int ticketId, int staffId, String event, String note) {
        em.createNativeQuery("INSERT INTO dbo.Parking_log (ticket_id, staff_id, action, action_time, note) VALUES (?,?,?,SYSDATETIME(),?)")
                .setParameter(1, ticketId).setParameter(2, staffId).setParameter(3, event).setParameter(4, note).executeUpdate();
    }

    /**
     * Drops the Ticket/Booking entries from the EclipseLink shared cache after
     * status changes made with native SQL. Native updates do not invalidate the
     * L2 cache, so customer-facing JPQL reads (e.g. My Bookings) would otherwise
     * keep showing the old status.
     */
    private void evictTicketAndBookingCaches(int ticketId, int bookingId) {
        try {
            JpaFactory.getEntityManagerFactory().getCache().evict(Ticket.class, ticketId);
            if (bookingId > 0) {
                JpaFactory.getEntityManagerFactory().getCache().evict(dto.Booking.class, bookingId);
            }
        } catch (RuntimeException ignored) {
            // Best-effort cache invalidation; never fail the scan because of it.
        }
    }

    private PricingrulesJpaController.FeeBreakdown applyCheckoutPayment(EntityManager em, int ticketId, int vehicleTypeId,
            java.sql.Timestamp entryTimestamp, java.sql.Timestamp checkoutAt, java.sql.Timestamp departureTimestamp,
            String paymentMethod, boolean isPaid) {
        PricingrulesJpaController.FeeBreakdown fee = calculateCheckoutFee(em, ticketId, vehicleTypeId,
                entryTimestamp, checkoutAt, departureTimestamp);
        int methodId = ensurePaymentMethod(em, paymentMethod);

        // Do not parameterize the CASE WHEN condition. EclipseLink rewrites a
        // bare "?=1" inside CASE WHEN into "CASE WHEN ?", producing invalid
        // T-SQL (SQL Server error 4145) at checkout. Build the paid branch in
        // Java instead so no conditional placeholder is sent to the database.
        String paidColumns = isPaid
                ? ", status='Verified', payment_time=GETDATE()"
                : "";
        String sql = "UPDATE dbo.Payment SET payment_method_id=?, amount=?, base_fee=?, extra_hours_fee=?, "
                + "peak_surcharge=?, overdue_fee=?, discount=?, final_amount=?, billed_hours=?"
                + paidColumns
                + ", note=N'Checkout fee finalized from booking-time rate snapshot' WHERE ticket_id=?";

        Query update = em.createNativeQuery(sql)
                .setParameter(1, methodId).setParameter(2, fee.finalAmount.add(fee.discount))
                .setParameter(3, fee.baseFee).setParameter(4, fee.extraHoursFee)
                .setParameter(5, fee.peakSurcharge).setParameter(6, fee.overdueFee)
                .setParameter(7, fee.discount).setParameter(8, fee.finalAmount)
                .setParameter(9, fee.billedHours).setParameter(10, ticketId);
        int updated = update.executeUpdate();
        if (updated == 0) {
            ensurePayment(em, ticketId, paymentMethod, fee.finalAmount.longValue(), isPaid);
        }
        return fee;
    }

    private void markManualPaymentReceived(EntityManager em, int ticketId, java.math.BigDecimal amount, int staffId, String paymentMethod) {
        int methodId = ensurePaymentMethod(em, paymentMethod);
        int updated = em.createNativeQuery(
                "UPDATE dbo.Payment SET payment_method_id=?, collected_by_staff_id=?, collected_amount=?, "
                + "status='Verified', payment_time=GETDATE(), note=N'Manual checkout payment verified' WHERE ticket_id=?")
                .setParameter(1, methodId).setParameter(2, staffId).setParameter(3, amount)
                .setParameter(4, ticketId).executeUpdate();
        if (updated == 0) {
            ensurePayment(em, ticketId, paymentMethod, amount.longValue(), true);
            em.createNativeQuery("UPDATE dbo.Payment SET collected_by_staff_id=?, collected_amount=? WHERE ticket_id=?")
                    .setParameter(1, staffId).setParameter(2, amount).setParameter(3, ticketId).executeUpdate();
        }
    }

    private PricingrulesJpaController.FeeBreakdown calculateCheckoutFee(EntityManager em, int ticketId,
            int vehicleTypeId, java.sql.Timestamp entryTimestamp, java.sql.Timestamp checkoutAt,
            java.sql.Timestamp departureTimestamp) {
        PricingrulesJpaController pricing = JpaFactory.getPricingrulesController();
        PricingrulesJpaController.FeeBreakdown current = pricing.calculateFee(vehicleTypeId,
                entryTimestamp, checkoutAt, departureTimestamp, JpaFactory.getSystemConfigController());
        List<Object[]> snapshots = em.createNativeQuery(
                "SELECT pricing_rule_id,rate_revision,snapshot_first_hour_price,snapshot_next_hour_price,"
                + "snapshot_max_daily_price,snapshot_rounding_minutes,discount,peak_surcharge "
                + "FROM dbo.Payment WHERE ticket_id=?")
                .setParameter(1, ticketId).setMaxResults(1).getResultList();
        if (snapshots.isEmpty()) return current;
        Object[] row = snapshots.get(0);
        if (row[2] == null || row[3] == null || row[4] == null) return current;
        FeeCalculator.Snapshot snapshot = new FeeCalculator.Snapshot(
                row[0] == null ? null : toInt(row[0]), row[1] == null ? 1 : toInt(row[1]),
                new BigDecimal(row[2].toString()), new BigDecimal(row[3].toString()),
                new BigDecimal(row[4].toString()), row[5] == null ? 60 : toInt(row[5]));
        BigDecimal discount = row[6] == null ? BigDecimal.ZERO : new BigDecimal(row[6].toString());
        BigDecimal peakSurcharge = row[7] == null
                ? BigDecimal.ZERO : new BigDecimal(row[7].toString());
        PricingrulesJpaController.FeeBreakdown result = pricing
                .calculateFeeFromSnapshotWithRateMetadata(snapshot, entryTimestamp, checkoutAt,
                        current.overdueFee, discount, peakSurcharge);
        result.ruleDayType = current.ruleDayType;
        result.billedNights = current.billedNights;
        return result;
    }

    private Object[] findAlternativeSlot(EntityManager em, int bookingId, String vehicleType,
            java.sql.Timestamp targetTimestamp, java.sql.Timestamp departureTimestamp) {
        List<Object[]> rows = em.createNativeQuery(
                "SELECT TOP 1 s.slot_id, s.slot_code, s.slot_type FROM dbo.Parking_slot s "
                        + "WHERE LOWER(LTRIM(RTRIM(s.status))) = 'empty' "
                        + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking b WHERE b.slot_id = s.slot_id "
                        + "AND b.booking_id <> ? AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied') "
                        + "AND ((b.target_time <= ? AND b.departure_time >= ?) OR (b.target_time <= ? AND b.departure_time >= ?)))")
                .setParameter(1, bookingId).setParameter(2, departureTimestamp != null ? departureTimestamp : targetTimestamp)
                .setParameter(3, targetTimestamp)
                .setParameter(4, targetTimestamp)
                .setParameter(5, departureTimestamp != null ? departureTimestamp : targetTimestamp)
                .setMaxResults(1).getResultList();
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void updateBookingAssignment(EntityManager em, int bookingId, int newSlotId, String note) {
        em.createNativeQuery("UPDATE dbo.Booking SET slot_id = ? WHERE booking_id = ?")
                .setParameter(1, newSlotId).setParameter(2, bookingId).executeUpdate();
    }

    private boolean isExpired(String status) { return status != null && status.trim().equalsIgnoreCase("expired"); }
    private boolean isCancelled(String status) { return status != null && status.trim().equalsIgnoreCase("cancelled"); }
    private boolean isFinished(String status) { return status != null && status.trim().equalsIgnoreCase("completed"); }
    private boolean isActiveBooking(String status) { return "active".equalsIgnoreCase(status); }
    private boolean isOccupiedBooking(String status) { return "occupied".equalsIgnoreCase(status); }
    private boolean isAvailableForCheckIn(String status) { return "reserved".equalsIgnoreCase(status) || "empty".equalsIgnoreCase(status); }

    /**
     * QR scan result — standalone class used by QRScanController.
     */
    public static final class ScanResult {
        private int httpStatus;
        private boolean success;
        private String action;
        private String message;
        private int ticketId;
        private int bookingId;
        private String slot;
        private String customerName;
        private String licensePlate;
        private String vehicleType;
        private String targetTime;
        private String entryTime;
        private String exitTime;
        private String status;
        private String errorCode;
        private Object parkingFee;
        private Object overdueFee;
        private Object refundAmount;
        private Object creditAmount;
        private int refundPercent;
        private int overstayMinutes;
        private boolean nextBookingExists;
        private boolean debtCreated;
        private Integer debtId;
        private String dueAt;
        private Object debtAmount;
        private boolean accountCustomer;
        private String paymentMethod;
        private boolean monthlyPass;
        private boolean slotMismatch;
        private String actualSlot;

        private ScanResult() {}

        static ScanResult success(String action, String message, int ticketId, String slot) {
            ScanResult r = new ScanResult();
            r.httpStatus = 200; r.success = true; r.action = action; r.message = message;
            r.ticketId = ticketId; r.slot = slot; return r;
        }

        static ScanResult error(int httpStatus, String errorCode, String message, int ticketId) {
            ScanResult r = new ScanResult();
            r.httpStatus = httpStatus; r.success = false; r.errorCode = errorCode;
            r.message = message; r.ticketId = ticketId; return r;
        }

        public int getHttpStatus() { return httpStatus; }
        public boolean isSuccess() { return success; }
        public String getAction() { return action; }
        public String getMessage() { return message; }
        public int getTicketId() { return ticketId; }
        public int getBookingId() { return bookingId; }
        public String getSlot() { return slot; }
        public String getCustomerName() { return customerName; }
        public String getLicensePlate() { return licensePlate; }
        public String getVehicleType() { return vehicleType; }
        public String getTargetTime() { return targetTime; }
        public String getEntryTime() { return entryTime; }
        public String getExitTime() { return exitTime; }
        public String getStatus() { return status; }
        public Object getParkingFee() { return parkingFee; }
        public Object getOverdueFee() { return overdueFee; }
        public Object getRefundAmount() { return refundAmount; }
        public Object getCreditAmount() { return creditAmount; }
        public int getRefundPercent() { return refundPercent; }
        public String getErrorCode() { return errorCode; }
        public int getOverstayMinutes() { return overstayMinutes; }
        public boolean isNextBookingExists() { return nextBookingExists; }
        public boolean isDebtCreated() { return debtCreated; }
        public Integer getDebtId() { return debtId; }
        public String getDueAt() { return dueAt; }
        public Object getDebtAmount() { return debtAmount; }
        public boolean isAccountCustomer() { return accountCustomer; }
        public String getPaymentMethod() { return paymentMethod; }
        public boolean isMonthlyPass() { return monthlyPass; }
        public boolean isSlotMismatch() { return slotMismatch; }
        public String getActualSlot() { return actualSlot; }
    }

    /* ── Integration Payments ───────────────────────── */

    /**
     * Creates a ticket for a booking or returns the existing ticket.
     * Evaluates {@link utils.SQLCommands#PAYMENT_BOOKING_TICKET_SOURCE_NATIVE},
     * {@link utils.SQLCommands#PAYMENT_INSERT_TICKET_NATIVE}, and
     * {@link utils.SQLCommands#PAYMENT_UPDATE_TICKET_QR_NATIVE}.
     *
     * @param bookingId booking id
     * @param paymentMethod payment method name
     * @param amount payment amount
     * @param paid whether payment is already paid
     * @return ticket view, or null when the booking does not exist
     */
    public TicketView createTicketForBooking(int bookingId, String paymentMethod, long amount, boolean paid) {
        return createBookingTicket(bookingId, paymentMethod, amount, paid, null);
    }

    /**
     * Creates a zero-charge booking ticket covered by a monthly pass.
     * The pass is attached directly to the ticket so checkout authorization
     * does not depend on a synthetic payment record.
     *
     * @param bookingId booking id
     * @param monthlyPassId active pass id validated by the payment controller
     * @return ticket view, or null when the booking does not exist
     */
    public TicketView createTicketForMonthlyPass(int bookingId, int monthlyPassId) {
        return createBookingTicket(bookingId, "Monthly Pass", 0L, true, monthlyPassId);
    }

    private TicketView createBookingTicket(int bookingId, String paymentMethod, long amount,
            boolean paid, Integer monthlyPassId) {
        synchronized (TICKET_LOCK) {
            EntityManager em = getEntityManager();
            try {
                em.getTransaction().begin();
                // Validate potential collision preventing duplicate tickets mapping identical bookings
                TicketView existing = findByBookingIdInTx(em, bookingId);
                if (existing != null) {
                    if (monthlyPassId != null) {
                        attachMonthlyPass(em, existing.ticketId, monthlyPassId);
                    } else {
                        ensurePayment(em, existing.ticketId, paymentMethod, amount, paid);
                    }
                    // Backfill the short code + claim token for confirmation emails.
                    String code = existing.getTicketCode();
                    String claim = existing.getClaimToken();
                    if (string(code).isEmpty() || string(claim).isEmpty()) {
                        code = QRUtils.generateTicketCode();
                        claim = QRUtils.generateToken();
                        em.createNativeQuery(
                                "UPDATE dbo.Ticket SET ticket_code = ?, guest_claim_token = ? WHERE ticket_id = ?")
                                .setParameter(1, code)
                                .setParameter(2, claim)
                                .setParameter(3, existing.ticketId)
                                .executeUpdate();
                        existing.setTicketCode(code);
                        existing.setClaimToken(claim);
                    }
                    em.getTransaction().commit();
                    existing.newlyCreated = false;
                    return existing;
                }

                // Extract essential parameters natively eliminating overhead mapping full entities
                List rows = em.createNativeQuery(SQLCommands.PAYMENT_BOOKING_TICKET_SOURCE_NATIVE)
                        .setParameter(1, bookingId)
                        .getResultList();
                if (rows.isEmpty()) {
                    em.getTransaction().rollback();
                    return null;
                }

                // Inject core database components directly guaranteeing sequential consistency
                Object[] bookingRow = (Object[]) rows.get(0);

                // Short human code + guest claim token are generated before the INSERT
                // so the static QR token can be derived deterministically from the code.
                String ticketCode = QRUtils.generateTicketCode();
                String claimToken = QRUtils.generateToken();
                String token = QRUtils.deriveToken(ticketCode);
                Query insertTicket = em.createNativeQuery(monthlyPassId == null
                        ? SQLCommands.PAYMENT_INSERT_TICKET_NATIVE
                        : SQLCommands.PAYMENT_INSERT_MONTHLY_PASS_TICKET_NATIVE)
                        .setParameter(1, bookingId)
                        .setParameter(2, bookingRow[2])
                        .setParameter(3, token)
                        .setParameter(4, "BOOKING_ID=" + bookingId);
                if (monthlyPassId != null) {
                    insertTicket.setParameter(5, monthlyPassId);
                }
                Object idValue = insertTicket.getSingleResult();
                int ticketId = toInt(idValue);

                // Build the visual QR from the derived static token and persist it
                // together with the short code + guest claim token.
                String qrText = QRUtils.buildQrText(ticketId, token);
                em.createNativeQuery(
                        "UPDATE dbo.Ticket SET qr_code = ?, ticket_code = ?, guest_claim_token = ? WHERE ticket_id = ?")
                        .setParameter(1, qrText)
                        .setParameter(2, ticketCode)
                        .setParameter(3, claimToken)
                        .setParameter(4, ticketId)
                        .executeUpdate();

                // Monthly passes are the financial authorization themselves. Other
                // bookings keep the existing per-ticket payment workflow.
                if (monthlyPassId == null) {
                    ensurePayment(em, ticketId, paymentMethod, amount, paid);
                }
                em.getTransaction().commit();

                TicketView view = new TicketView(ticketId, bookingId, qrText, "ACTIVE", string(bookingRow[1]));
                view.setTicketCode(ticketCode);
                view.setClaimToken(claimToken);
                view.newlyCreated = true;
                return view;
            } catch (RuntimeException exception) {
                if (em.getTransaction().isActive()) {
                    em.getTransaction().rollback();
                }
                throw exception;
            } finally {
                em.close();
            }
        }
    }

    /**
     * Creates or returns a paid ticket for a booking.
     *
     * @param bookingId booking id
     * @param paymentMethod payment method name
     * @param amount payment amount
     * @return ticket view, or null when the booking does not exist
     */
    public TicketView createTicketForPaidBooking(int bookingId, String paymentMethod, long amount) {
        return createTicketForBooking(bookingId, paymentMethod, amount, true);
    }

    /**
     * Finds a ticket by VNPay transaction reference.
     * Evaluates {@link utils.SQLCommands#PAYMENT_TICKET_BY_TXN_REF_NATIVE}.
     *
     * @param txnRef transaction reference
     * @return ticket view, or null when not found
     */
    public TicketView findByTxnRef(String txnRef) {
        EntityManager em = getEntityManager();
        try {
            List rows = em.createNativeQuery(SQLCommands.PAYMENT_TICKET_BY_TXN_REF_NATIVE)
                    .setParameter(1, txnRef)
                    .getResultList();
            if (rows.isEmpty()) {
                return null;
            }
            return toTicketView((Object[]) rows.get(0));
        } finally {
            em.close();
        }
    }

    /**
     * Marks payment status for tickets associated with a booking.
     * Evaluates {@link utils.SQLCommands#PAYMENT_MARK_STATUS_BY_BOOKING_NATIVE}.
     *
     * @param bookingId booking id
     * @param status payment status
     * @param note update note
     */
    public void markPaymentStatusByBooking(int bookingId, String status, String note) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            em.createNativeQuery(SQLCommands.PAYMENT_MARK_STATUS_BY_BOOKING_NATIVE)
                    .setParameter(1, status)
                    .setParameter(2, note)
                    .setParameter(3, bookingId)
                    .setParameter(4, bookingId)
                    .executeUpdate();
            em.getTransaction().commit();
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
     * Finds a ticket for a booking inside an existing transaction.
     * Evaluates {@link utils.SQLCommands#PAYMENT_TICKET_BY_BOOKING_NATIVE}.
     *
     * @param em entity manager bridging context boundaries
     * @param bookingId target connection id
     * @return ticket view mapping result or null
     */
    private TicketView findByBookingIdInTx(EntityManager em, int bookingId) {
        List rows = em.createNativeQuery(SQLCommands.PAYMENT_TICKET_BY_BOOKING_NATIVE)
                .setParameter(1, bookingId)
                .getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        return toTicketView((Object[]) rows.get(0));
    }

    /**
     * Creates or updates a payment row for a ticket.
     * Evaluates {@link utils.SQLCommands#PAYMENT_UPSERT_FOR_TICKET_NATIVE}.
     * Applies conditional UPSERT syntax handling mapping gaps reliably.
     *
     * @param em active entity manager context
     * @param ticketId primary associative key
     * @param paymentMethod name controlling selection logic
     * @param amount target value
     * @param paid toggle evaluating commitment status
     */
    private void ensurePayment(EntityManager em, int ticketId, String paymentMethod, long amount, boolean paid) {
        int methodId = ensurePaymentMethod(em, paymentMethod);
        String status = paid ? "Verified" : "Pending";
        Object[] context = loadBookingChargeContext(em, ticketId);
        PricingrulesJpaController.FeeBreakdown fee;
        RevenueSource source = RevenueSource.STANDARD_BOOKING;
        java.util.Date arrival = null;
        java.util.Date departure = null;
        if (context != null) {
            int vehicleTypeId = toInt(context[0]);
            arrival = (java.util.Date) context[1];
            departure = (java.util.Date) context[2];
            source = RevenueSource.fromBookingSource(string(context[3]));
            fee = JpaFactory.getPricingrulesController().calculateFee(vehicleTypeId, arrival, departure,
                    null, JpaFactory.getSystemConfigController());
        } else {
            BigDecimal money = BigDecimal.valueOf(Math.max(0L, amount));
            fee = new PricingrulesJpaController.FeeBreakdown();
            fee.baseAmount = money;
            fee.baseFee = money;
            fee.finalAmount = money;
        }

        List existing = em.createNativeQuery(
                "SELECT payment_id,status,pricing_rule_id,rate_revision,snapshot_first_hour_price,"
                + "snapshot_next_hour_price,snapshot_max_daily_price,snapshot_rounding_minutes,"
                + "discount,peak_surcharge FROM dbo.Payment WITH (UPDLOCK,HOLDLOCK) WHERE ticket_id=?")
                .setParameter(1, ticketId).getResultList();
        if (!existing.isEmpty()) {
            Object[] payment = (Object[]) existing.get(0);
            String existingStatus = string(payment[1]).trim().toLowerCase();
            if ("paid".equals(existingStatus) || "verified".equals(existingStatus)
                    || "completed".equals(existingStatus) || "success".equals(existingStatus)) {
                return;
            }
            if (arrival != null && departure != null
                    && payment[4] != null && payment[5] != null && payment[6] != null) {
                FeeCalculator.Snapshot storedSnapshot = new FeeCalculator.Snapshot(
                        payment[2] == null ? null : toInt(payment[2]),
                        payment[3] == null ? 1 : toInt(payment[3]),
                        new BigDecimal(payment[4].toString()),
                        new BigDecimal(payment[5].toString()),
                        new BigDecimal(payment[6].toString()),
                        payment[7] == null ? 60 : toInt(payment[7]));
                BigDecimal storedDiscount = payment[8] == null
                        ? BigDecimal.ZERO : new BigDecimal(payment[8].toString());
                BigDecimal storedPeak = payment[9] == null
                        ? BigDecimal.ZERO : new BigDecimal(payment[9].toString());
                fee = JpaFactory.getPricingrulesController()
                        .calculateFeeFromSnapshotWithRateMetadata(storedSnapshot,
                                arrival, departure, BigDecimal.ZERO, storedDiscount, storedPeak);
            }
            em.createNativeQuery(
                    "UPDATE dbo.Payment SET payment_method_id=?,amount=?,discount=?,final_amount=?,status=?,"
                    + "revenue_source=?,pricing_rule_id=?,rate_revision=?,snapshot_first_hour_price=?,"
                    + "snapshot_next_hour_price=?,snapshot_max_daily_price=?,snapshot_rounding_minutes=?,"
                    + "price_snapshot_at=COALESCE(price_snapshot_at,GETDATE()),base_fee=?,extra_hours_fee=?,"
                    + "peak_surcharge=?,overdue_fee=?,billed_hours=?,note=N'Booking amount recalculated from immutable rate snapshot' "
                    + "WHERE payment_id=?")
                    .setParameter(1, methodId).setParameter(2, fee.finalAmount.add(fee.discount))
                    .setParameter(3, fee.discount).setParameter(4, fee.finalAmount).setParameter(5, status)
                    .setParameter(6, source.name()).setParameter(7, fee.pricingRuleId)
                    .setParameter(8, fee.rateRevision).setParameter(9, fee.snapshotFirstHourPrice)
                    .setParameter(10, fee.snapshotNextHourPrice).setParameter(11, fee.snapshotMaxDailyPrice)
                    .setParameter(12, fee.snapshotRoundingMinutes).setParameter(13, fee.baseFee)
                    .setParameter(14, fee.extraHoursFee).setParameter(15, fee.peakSurcharge)
                    .setParameter(16, fee.overdueFee).setParameter(17, fee.billedHours)
                    .setParameter(18, toInt(payment[0])).executeUpdate();
            return;
        }

        em.createNativeQuery(
                "INSERT INTO dbo.Payment (ticket_id,payment_method_id,amount,discount,final_amount,status,note,"
                + "revenue_source,pricing_rule_id,rate_revision,snapshot_first_hour_price,snapshot_next_hour_price,"
                + "snapshot_max_daily_price,snapshot_rounding_minutes,price_snapshot_at,base_fee,extra_hours_fee,"
                + "peak_surcharge,overdue_fee,billed_hours) VALUES (?,?,?,?,?,?,N'Booking price snapshot created',"
                + "?,?,?,?,?,?,?,GETDATE(),?,?,?,?,?)")
                .setParameter(1, ticketId).setParameter(2, methodId)
                .setParameter(3, fee.finalAmount.add(fee.discount)).setParameter(4, fee.discount)
                .setParameter(5, fee.finalAmount).setParameter(6, status).setParameter(7, source.name())
                .setParameter(8, fee.pricingRuleId).setParameter(9, fee.rateRevision)
                .setParameter(10, fee.snapshotFirstHourPrice).setParameter(11, fee.snapshotNextHourPrice)
                .setParameter(12, fee.snapshotMaxDailyPrice).setParameter(13, fee.snapshotRoundingMinutes)
                .setParameter(14, fee.baseFee).setParameter(15, fee.extraHoursFee)
                .setParameter(16, fee.peakSurcharge).setParameter(17, fee.overdueFee)
                .setParameter(18, fee.billedHours).executeUpdate();
    }

    private Object[] loadBookingChargeContext(EntityManager em, int ticketId) {
        List<Object[]> rows = em.createNativeQuery(
                "SELECT b.vehicle_type_id,b.target_time,b.departure_time,b.source_type FROM dbo.Ticket t "
                + "JOIN dbo.Booking b ON b.booking_id=t.booking_id WHERE t.ticket_id=?")
                .setParameter(1, ticketId).setMaxResults(1).getResultList();
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void attachMonthlyPass(EntityManager em, int ticketId, int monthlyPassId) {
        em.createNativeQuery(SQLCommands.PAYMENT_ATTACH_MONTHLY_PASS_TICKET_NATIVE)
                .setParameter(1, monthlyPassId)
                .setParameter(2, ticketId)
                .executeUpdate();
    }

    /**
     * Finds or creates a payment method dynamically tracking configuration mapping constraints.
     * Evaluates {@link utils.SQLCommands#PAYMENT_METHOD_ID_BY_NAME_NATIVE} and
     * {@link utils.SQLCommands#PAYMENT_INSERT_METHOD_NATIVE}.
     *
     * @param em entity manager spanning current logic transaction
     * @param paymentMethod string matching known classifications
     * @return identified configuration key
     */
    private int ensurePaymentMethod(EntityManager em, String paymentMethod) {
        String normalized = "VNPay".equalsIgnoreCase(paymentMethod) ? "VNPay" : "Cash";
        List rows = em.createNativeQuery(SQLCommands.PAYMENT_METHOD_ID_BY_NAME_NATIVE)
                .setParameter(1, normalized)
                .getResultList();
        if (!rows.isEmpty()) {
            return toInt(rows.get(0));
        }
        Object idValue = em.createNativeQuery(SQLCommands.PAYMENT_INSERT_METHOD_NATIVE)
                .setParameter(1, normalized)
                .getSingleResult();
        return toInt(idValue);
    }

    /**
     * Converts a native query row directly into a domain abstraction TicketView.
     *
     * @param row unmapped object group
     * @return translated object instance
     */
    private TicketView toTicketView(Object[] row) {
        return new TicketView(toInt(row[0]), toInt(row[1]), string(row[2]), string(row[3]), string(row[4]));
    }

    /**
     * Coerces arbitrary database return values into standard integer definitions.
     *
     * @param value source element
     * @return safe int output
     */
    private int toInt(Object value) {
        return value instanceof Number ? ((Number) value).intValue() : Integer.parseInt(value.toString());
    }

    /**
     * Converts potentially nullable database string constructs safely.
     *
     * @param value source element
     * @return standard non-null string
     */
    private String string(Object value) {
        return value == null ? "" : value.toString();
    }

    /**
     * Lightweight ticket response used by PaymentController separating visualization states.
     */
    public static final class TicketView {
        private final int ticketId;
        private final int bookingId;
        private final String qrText;
        private final String status;
        private final String slotCode;
        private boolean newlyCreated;
        private String ticketCode;
        private String claimToken;

        /**
         * Creates a ticket view carrying visualization properties.
         *
         * @param ticketId ticket id
         * @param bookingId booking id
         * @param qrText QR text
         * @param status ticket status
         * @param slotCode slot code
         */
        public TicketView(int ticketId, int bookingId, String qrText, String status, String slotCode) {
            this.ticketId = ticketId;
            this.bookingId = bookingId;
            this.qrText = qrText;
            this.status = status;
            this.slotCode = slotCode;
        }

        public int getTicketId() { return ticketId; }
        public int getBookingId() { return bookingId; }
        public String getQrText() { return qrText; }
        public String getStatus() { return status; }
        public String getSlotCode() { return slotCode; }
        public boolean isNewlyCreated() { return newlyCreated; }
        public String getTicketCode() { return ticketCode; }
        public String getClaimToken() { return claimToken; }
        public void setTicketCode(String ticketCode) { this.ticketCode = ticketCode; }
        public void setClaimToken(String claimToken) { this.claimToken = claimToken; }
    }
}
