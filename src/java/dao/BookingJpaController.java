/* ── Class Header ───────────────────────── */
/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Booking;
import java.io.Serializable;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;
import dto.Parkingslot;
import dto.Vehicletype;
import dto.Refundexception;
import dto.Ticket;
import dto.Payment;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import java.util.Date;
import constants.SQLCommands;
import utils.JpaFactory;

/**
 * Controller class for managing Booking entities via JPA.
 * Responsible for overseeing complex booking state transitions, validating overlaps,
 * running expiry jobs, and maintaining consistent slot availability mapping.
 *
 * @author Walter Otter
 */
public class BookingJpaController implements Serializable {

    public BookingJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    /**
     * Bootstraps a fresh EntityManager to drive database instructions.
     *
     * @return the ready EntityManager object
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Core CRUD Operations ───────────────────────── */

    /**
     * Embeds a fresh Booking object into the managed context mapping.
     * Establishes relationships spanning vehicles and parking slots gracefully.
     *
     * @param booking the booking entity defining creation rules
     * @throws PreexistingEntityException if identity duplications exist
     * @throws Exception catching unexpected configuration anomalies
     */
    public void create(Booking booking) throws PreexistingEntityException, Exception {
        if (booking.getRefundexceptionList() == null) {
            booking.setRefundexceptionList(new ArrayList<Refundexception>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            // Bind existing database records tracking allocation dependencies
            Parkingslot slotId = booking.getSlotId();
            if (slotId != null) {
                slotId = em.getReference(slotId.getClass(), slotId.getSlotId());
                booking.setSlotId(slotId);
            }
            Vehicletype vehicleTypeId = booking.getVehicleTypeId();
            if (vehicleTypeId != null) {
                vehicleTypeId = em.getReference(vehicleTypeId.getClass(), vehicleTypeId.getVehicleTypeId());
                booking.setVehicleTypeId(vehicleTypeId);
            }
            List<Refundexception> attachedRefundexceptionList = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionListRefundexceptionToAttach : booking.getRefundexceptionList()) {
                refundexceptionListRefundexceptionToAttach = em.getReference(refundexceptionListRefundexceptionToAttach.getClass(), refundexceptionListRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionList.add(refundexceptionListRefundexceptionToAttach);
            }
            booking.setRefundexceptionList(attachedRefundexceptionList);
            em.persist(booking);
            // Append back-references solidifying dual-sided mapping paths
            if (slotId != null) {
                slotId.getBookingList().add(booking);
                slotId = em.merge(slotId);
            }
            if (vehicleTypeId != null) {
                vehicleTypeId.getBookingList().add(booking);
                vehicleTypeId = em.merge(vehicleTypeId);
            }
            for (Refundexception refundexceptionListRefundexception : booking.getRefundexceptionList()) {
                Booking oldBookingIdOfRefundexceptionListRefundexception = refundexceptionListRefundexception.getBookingId();
                refundexceptionListRefundexception.setBookingId(booking);
                refundexceptionListRefundexception = em.merge(refundexceptionListRefundexception);
                if (oldBookingIdOfRefundexceptionListRefundexception != null) {
                    oldBookingIdOfRefundexceptionListRefundexception.getRefundexceptionList().remove(refundexceptionListRefundexception);
                    oldBookingIdOfRefundexceptionListRefundexception = em.merge(oldBookingIdOfRefundexceptionListRefundexception);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findBooking(booking.getBookingId()) != null) {
                throw new PreexistingEntityException("Booking " + booking + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Resolves updates on existing Booking entities reconciling relation links securely.
     *
     * @param booking payload containing revised fields mapping updates
     * @throws NonexistentEntityException if targeted identifier drops from table
     * @throws Exception mapping unexpected framework flaws 
     */
    public void edit(Booking booking) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            // Obtain history avoiding corrupting unchanged background variables
            Booking persistentBooking = em.find(Booking.class, booking.getBookingId());
            Parkingslot slotIdOld = persistentBooking.getSlotId();
            Parkingslot slotIdNew = booking.getSlotId();
            Vehicletype vehicleTypeIdOld = persistentBooking.getVehicleTypeId();
            Vehicletype vehicleTypeIdNew = booking.getVehicleTypeId();
            List<Refundexception> refundexceptionListOld = persistentBooking.getRefundexceptionList();
            List<Refundexception> refundexceptionListNew = booking.getRefundexceptionList();
            if (slotIdNew != null) {
                slotIdNew = em.getReference(slotIdNew.getClass(), slotIdNew.getSlotId());
                booking.setSlotId(slotIdNew);
            }
            if (vehicleTypeIdNew != null) {
                vehicleTypeIdNew = em.getReference(vehicleTypeIdNew.getClass(), vehicleTypeIdNew.getVehicleTypeId());
                booking.setVehicleTypeId(vehicleTypeIdNew);
            }
            List<Refundexception> attachedRefundexceptionListNew = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionListNewRefundexceptionToAttach : refundexceptionListNew) {
                refundexceptionListNewRefundexceptionToAttach = em.getReference(refundexceptionListNewRefundexceptionToAttach.getClass(), refundexceptionListNewRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionListNew.add(refundexceptionListNewRefundexceptionToAttach);
            }
            refundexceptionListNew = attachedRefundexceptionListNew;
            booking.setRefundexceptionList(refundexceptionListNew);
            booking = em.merge(booking);
            // Drop older obsolete dependencies establishing fresh references
            if (slotIdOld != null && !slotIdOld.equals(slotIdNew)) {
                slotIdOld.getBookingList().remove(booking);
                slotIdOld = em.merge(slotIdOld);
            }
            if (slotIdNew != null && !slotIdNew.equals(slotIdOld)) {
                slotIdNew.getBookingList().add(booking);
                slotIdNew = em.merge(slotIdNew);
            }
            if (vehicleTypeIdOld != null && !vehicleTypeIdOld.equals(vehicleTypeIdNew)) {
                vehicleTypeIdOld.getBookingList().remove(booking);
                vehicleTypeIdOld = em.merge(vehicleTypeIdOld);
            }
            if (vehicleTypeIdNew != null && !vehicleTypeIdNew.equals(vehicleTypeIdOld)) {
                vehicleTypeIdNew.getBookingList().add(booking);
                vehicleTypeIdNew = em.merge(vehicleTypeIdNew);
            }
            for (Refundexception refundexceptionListOldRefundexception : refundexceptionListOld) {
                if (!refundexceptionListNew.contains(refundexceptionListOldRefundexception)) {
                    refundexceptionListOldRefundexception.setBookingId(null);
                    refundexceptionListOldRefundexception = em.merge(refundexceptionListOldRefundexception);
                }
            }
            for (Refundexception refundexceptionListNewRefundexception : refundexceptionListNew) {
                if (!refundexceptionListOld.contains(refundexceptionListNewRefundexception)) {
                    Booking oldBookingIdOfRefundexceptionListNewRefundexception = refundexceptionListNewRefundexception.getBookingId();
                    refundexceptionListNewRefundexception.setBookingId(booking);
                    refundexceptionListNewRefundexception = em.merge(refundexceptionListNewRefundexception);
                    if (oldBookingIdOfRefundexceptionListNewRefundexception != null && !oldBookingIdOfRefundexceptionListNewRefundexception.equals(booking)) {
                        oldBookingIdOfRefundexceptionListNewRefundexception.getRefundexceptionList().remove(refundexceptionListNewRefundexception);
                        oldBookingIdOfRefundexceptionListNewRefundexception = em.merge(oldBookingIdOfRefundexceptionListNewRefundexception);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = booking.getBookingId();
                if (findBooking(id) == null) {
                    throw new NonexistentEntityException("The booking with id " + id + " no longer exists.");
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
     * Obliterates matching Booking tracking items stripping connecting boundaries.
     *
     * @param id primary matching integer
     * @throws NonexistentEntityException if matching yields zero items
     */
    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Booking booking;
            try {
                booking = em.getReference(Booking.class, id);
                booking.getBookingId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The booking with id " + id + " no longer exists.", enfe);
            }
            Parkingslot slotId = booking.getSlotId();
            if (slotId != null) {
                slotId.getBookingList().remove(booking);
                slotId = em.merge(slotId);
            }
            Vehicletype vehicleTypeId = booking.getVehicleTypeId();
            if (vehicleTypeId != null) {
                vehicleTypeId.getBookingList().remove(booking);
                vehicleTypeId = em.merge(vehicleTypeId);
            }
            List<Refundexception> refundexceptionList = booking.getRefundexceptionList();
            for (Refundexception refundexceptionListRefundexception : refundexceptionList) {
                refundexceptionListRefundexception.setBookingId(null);
                refundexceptionListRefundexception = em.merge(refundexceptionListRefundexception);
            }
            em.remove(booking);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Retrieval Operations ───────────────────────── */

    /**
     * Grabs an unfiltered list containing full table entries.
     *
     * @return continuous set covering all bookings
     */
    public List<Booking> findBookingEntities() {
        return findBookingEntities(true, -1, -1);
    }

    /**
     * Limits return volume spanning starting locations and sizing constraints.
     *
     * @param maxResults integer limit clamping selection size
     * @param firstResult initial jump offset index
     * @return slice incorporating requested objects
     */
    public List<Booking> findBookingEntities(int maxResults, int firstResult) {
        return findBookingEntities(false, maxResults, firstResult);
    }

    /**
     * Internal bridging framework enforcing constraints across criteria elements.
     *
     * @param all boolean ignoring restrictions safely
     * @param maxResults clamped upper threshold integer
     * @param firstResult cursor mapping coordinate 
     * @return mapping outcome matching definitions
     */
    private List<Booking> findBookingEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Booking.class));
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
     * Maps standalone booking identities fetching complete entity wrappers.
     *
     * @param id booking tracking integer
     * @return populated object handling mapping requests
     */
    public Booking findBooking(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Booking.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Returns a solitary integer validating overall stored volumes.
     *
     * @return sum accounting stored tracking elements
     */
    public int getBookingCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Booking> rt = cq.from(Booking.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /* ── State Machine & Operations ───────────────────────── */

    /**
     * Expires abandoned VNPay bookings that never produced a ticket.
     * Flushes unfulfilled booking rows freeing associated stalled capacity.
     *
     * @param timeoutMinutes minutes before an unpaid VNPay booking expires
     * @return updated booking count tracking changed rows
     */
    public int expireAbandonedPayments(int timeoutMinutes) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            // Sweep obsolete bookings terminating abandoned financial flows safely
            int expired = em.createNativeQuery(
                    "UPDATE dbo.Booking SET status = 'expired', cancellation_reason = 'VNPay payment abandoned' "
                    + "WHERE LOWER(LTRIM(RTRIM(status))) = 'active' AND vnpay_txn_ref IS NOT NULL "
                    + "AND created_at < DATEADD(minute, -?, GETDATE()) "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = dbo.Booking.booking_id)")
                    .setParameter(1, Math.max(1, timeoutMinutes))
                    .executeUpdate();
            
            // Reconcile underlying slot status dropping obsolete reservations
            em.createNativeQuery(
                    "UPDATE dbo.Parking_slot SET status = 'Empty' WHERE LOWER(LTRIM(RTRIM(status))) = 'reserved' "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Booking b WHERE b.slot_id = dbo.Parking_slot.slot_id "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review'))")
                    .executeUpdate();
            em.getTransaction().commit();
            return expired;
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Synchronizes physical slot status to 'Reserved' for confirmed advance bookings
     * whose target arrival time has entered the imminent arrival window (e.g. within 30 minutes).
     *
     * @param windowMinutes minutes look-ahead horizon (default 30)
     * @return count of slots updated to Reserved
     */
    public int syncImminentSlotReservations(int windowMinutes) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            int updated = em.createNativeQuery(
                    "UPDATE s SET s.status = 'Reserved' "
                    + "FROM dbo.Parking_slot s "
                    + "JOIN dbo.Booking b ON b.slot_id = s.slot_id "
                    + "WHERE LOWER(LTRIM(RTRIM(s.status))) IN ('empty', 'available') "
                    + "AND COALESCE(s.is_active, 1) = 1 "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active', 'confirmed') "
                    + "AND b.target_time <= DATEADD(minute, ?, GETDATE()) "
                    + "AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > GETDATE() "
                    + "AND NOT EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = b.booking_id AND t.check_out_time IS NULL)")
                    .setParameter(1, Math.max(1, windowMinutes))
                    .executeUpdate();
            em.getTransaction().commit();
            return updated;
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Creates an advance booking after checking slot and vehicle conflicts.
     * Allows one customer to reserve multiple slots in the same time range while
     * rejecting duplicate vehicle or slot reservations safely.
     *
     * @param booking booking entity with customer/window data
     * @param holdId optional hold id protecting early assignments
     * @param holdToken optional hold token authenticating user intent
     * @return new booking id, or a negative business-rule code (-1 slot,
     *         -2 vehicle, -3 active limit, -4 customer overlap, -5 no-show,
     *         -6 blacklist)
     */
    public int createAdvanceBooking(Booking booking, Integer holdId, String holdToken) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();

            String sourceType = normalizeSourceType(booking.getSourceType());
            booking.setSourceType(sourceType);
            boolean isStaffCreated = "STAFF".equals(sourceType) || "WALK_IN".equals(sourceType);

            // Blacklist is an unconditional gate for both public and staff-created
            // bookings. A linked account is blocked when its email or any of its
            // registered/monthly-pass plates appears on the blacklist, even when
            // the current booking submits a different otherwise-clean plate.
            Integer accountCustomerId = booking.getCustomer() == null
                    ? null : booking.getCustomer().getCustomerId();
            Number blacklistMatches = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Blacklist WITH (UPDLOCK, HOLDLOCK) WHERE "
                    + "(email_normalized IS NOT NULL AND email_normalized = "
                    + "LOWER(NULLIF(LTRIM(RTRIM(CAST(? AS varchar(255)))), ''))) OR "
                    + "(license_plate_normalized IS NOT NULL AND license_plate_normalized = "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(CAST(? AS varchar(20)))), '-', ''), ' ', ''), '.', ''))) OR "
                    + "EXISTS (SELECT 1 FROM dbo.Customer c WHERE "
                    + "((? IS NOT NULL AND c.customer_id = ?) OR "
                    + "LOWER(LTRIM(RTRIM(c.email))) = LOWER(LTRIM(RTRIM(CAST(? AS varchar(255)))))) AND ("
                    + "(email_normalized IS NOT NULL AND email_normalized = LOWER(NULLIF(LTRIM(RTRIM(c.email)), ''))) "
                    + "OR (license_plate_normalized IS NOT NULL AND EXISTS (SELECT 1 FROM dbo.Vehicle v "
                    + "WHERE v.customer_id = c.customer_id AND license_plate_normalized = "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(v.license_plate)), '-', ''), ' ', ''), '.', '')))) "
                    + "OR (license_plate_normalized IS NOT NULL AND EXISTS (SELECT 1 FROM dbo.Monthly_pass mp "
                    + "WHERE mp.customer_id = c.customer_id AND license_plate_normalized = "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(mp.license_plate)), '-', ''), ' ', ''), '.', ''))))))")
                    .setParameter(1, booking.getCustomerEmail())
                    .setParameter(2, booking.getLicensePlate())
                    .setParameter(3, accountCustomerId)
                    .setParameter(4, accountCustomerId)
                    .setParameter(5, booking.getCustomerEmail())
                    .getSingleResult();
            if (blacklistMatches != null && blacklistMatches.longValue() > 0L) {
                em.getTransaction().rollback();
                return -6; // BLACKLISTED_CUSTOMER
            }

            // 1. Check No-Show Block (unless staff-created)
            if (!isStaffCreated) {
                int noShowLimit = 3;
                int windowDays = 30;
                try {
                    SystemConfigJpaController configDao = JpaFactory.getSystemConfigController();
                    String limitStr = configDao.getValue("NO_SHOW_LIMIT");
                    if (limitStr != null) noShowLimit = Math.max(0, Integer.parseInt(limitStr.trim()));
                    String windowStr = configDao.getValue("NO_SHOW_WINDOW_DAYS");
                    if (windowStr != null) windowDays = Math.max(1, Integer.parseInt(windowStr.trim()));
                } catch (Exception e) {
                    // fallback to defaults
                }

                Date sinceDate = new Date(System.currentTimeMillis() - windowDays * 24L * 60L * 60L * 1000L);
                
                // Count no-shows by email
                String noShowSql = "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE "
                        + "LOWER(customer_email) = LOWER(?) "
                        + "AND LOWER(status) = 'expired' AND cancellation_reason LIKE 'No-show:%' "
                        + "AND target_time >= ?";
                Number noShowCount = (Number) em.createNativeQuery(noShowSql)
                        .setParameter(1, booking.getCustomerEmail())
                        .setParameter(2, sinceDate)
                        .getSingleResult();
                if (noShowCount != null && noShowCount.intValue() >= noShowLimit) {
                    em.getTransaction().rollback();
                    return -5; // RESTRICTED_BY_NO_SHOW
                }
            }

            // 2. Check Active Booking Count Limit (unless staff-created)
            if (!isStaffCreated) {
                int maxActive = 5;
                try {
                    SystemConfigJpaController configDao = JpaFactory.getSystemConfigController();
                    String maxStr = configDao.getValue("MAX_ACTIVE_BOOKINGS_PER_USER");
                    if (maxStr != null) maxActive = Math.max(1, Integer.parseInt(maxStr.trim()));
                } catch (Exception e) {
                    // fallback to default
                }

                String countSql = "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE "
                        + "LOWER(customer_email) = LOWER(?) "
                        + "AND LOWER(status) IN ('active','occupied','pending-approval','needs-review')";
                Number activeCount = (Number) em.createNativeQuery(countSql)
                        .setParameter(1, booking.getCustomerEmail())
                        .getSingleResult();
                if (activeCount != null && activeCount.intValue() >= maxActive) {
                    em.getTransaction().rollback();
                    return -3; // ACTIVE_LIMIT_EXCEEDED
                }
            }

            // 3. Check Vehicle Overlap (license plate conflict)
            Number vehicleConflicts = ((Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(license_plate)),'-',''),' ',''),'.','')) = "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(?)),'-',''),' ',''),'.','')) "
                    + "AND LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND target_time < ? AND COALESCE(departure_time, DATEADD(hour, 2, target_time)) > ?")
                    .setParameter(1, booking.getLicensePlate())
                    .setParameter(2, booking.getDepartureTime())
                    .setParameter(3, booking.getTargetTime())
                    .getSingleResult()).longValue();
            if (vehicleConflicts.longValue() > 0L) {
                em.getTransaction().rollback();
                return -2; // VEHICLE_TIME_CONFLICT
            }

            // 4. Release existing hold configurations shifting possession securely
            if (holdId != null && holdId.intValue() > 0 && holdToken != null && !holdToken.trim().isEmpty()) {
                int consumed = em.createNativeQuery(
                        "UPDATE dbo.Slot_hold SET status = 'consumed', release_reason = 'booking created' "
                        + "WHERE slot_hold_id = ? AND hold_token = ? AND slot_id = ? "
                        + "AND LOWER(LTRIM(RTRIM(status))) = 'active' AND hold_until > GETDATE()")
                        .setParameter(1, holdId)
                        .setParameter(2, holdToken.trim())
                        .setParameter(3, booking.getSlotId().getSlotId())
                        .executeUpdate();
                if (consumed == 0) {
                    em.getTransaction().rollback();
                    return -1;
                }
            }

            // 5. Double check slot utilization blocking double bookings definitively
            //    Apply BOOKING_TURNAROUND_BUFFER_MINUTES to the requested window.
            int bufferMinutes = 5; // default
            try {
                String bufStr = JpaFactory.getSystemConfigController().getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
                if (bufStr != null && !bufStr.trim().isEmpty()) {
                    bufferMinutes = Math.max(0, Integer.parseInt(bufStr.trim()));
                }
            } catch (Exception e) {
                // fallback to default 5
            }
            Long slotConflicts = ((Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE slot_id = ? "
                    + "AND ( (LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND target_time < DATEADD(minute, ?, ?) "
                    + "AND DATEADD(minute, -?, ?) < COALESCE(departure_time, DATEADD(hour, 2, target_time))) "
                    + "OR EXISTS (SELECT 1 FROM dbo.Ticket t WHERE t.booking_id = dbo.Booking.booking_id "
                    + "AND t.entry_time IS NOT NULL AND t.check_out_time IS NULL "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(t.status, '')))) NOT IN ('CANCELLED','EXPIRED')) )")
                    .setParameter(1, booking.getSlotId().getSlotId())
                    .setParameter(2, bufferMinutes)
                    .setParameter(3, booking.getDepartureTime())
                    .setParameter(4, bufferMinutes)
                    .setParameter(5, booking.getTargetTime())
                    .getSingleResult()).longValue();
            if (slotConflicts.longValue() > 0L) {
                em.getTransaction().rollback();
                return -1;
            }

            // 5b. Reject slots that are inactive, removed, or sit under an inactive
            //     building/floor/zone (matches the customer slot map availability).
            Number activeSlot = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Parking_slot ps "
                    + "JOIN dbo.Parking_area pa ON ps.area_id = pa.area_id "
                    + "LEFT JOIN dbo.Floor fl ON pa.floor_id = fl.floor_id "
                    + "LEFT JOIN dbo.Building bd ON fl.building_id = bd.building_id "
                    + "WHERE ps.slot_id = ? "
                    + "AND COALESCE(ps.is_active, 1) = 1 "
                    + "AND LOWER(LTRIM(RTRIM(COALESCE(ps.status, '')))) <> 'removed' "
                    + "AND COALESCE(pa.is_active, 1) = 1 "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(pa.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(fl.status, 'ACTIVE')))) = 'ACTIVE' "
                    + "AND UPPER(LTRIM(RTRIM(COALESCE(bd.status, 'ACTIVE')))) = 'ACTIVE'")
                    .setParameter(1, booking.getSlotId().getSlotId())
                    .getSingleResult();
            if (activeSlot == null || activeSlot.longValue() == 0L) {
                em.getTransaction().rollback();
                return -1;
            }

            // 6. Insert the booking with its source and optional linked customer.
            Object idValue = em.createNativeQuery(
                    "INSERT INTO dbo.Booking (customer_name, customer_email, license_plate, "
                    + "vehicle_type_id, slot_id, target_time, departure_time, payment_method, vnpay_txn_ref, "
                    + "source_type, created_by_staff_id, idempotency_key, customer_id, status, created_at) "
                    + "OUTPUT INSERTED.booking_id VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'active', GETDATE())")
                    .setParameter(1, booking.getCustomerName())
                    .setParameter(2, booking.getCustomerEmail())
                    .setParameter(3, booking.getLicensePlate())
                    .setParameter(4, booking.getVehicleTypeId().getVehicleTypeId())
                    .setParameter(5, booking.getSlotId().getSlotId())
                    .setParameter(6, booking.getTargetTime())
                    .setParameter(7, booking.getDepartureTime())
                    .setParameter(8, booking.getPaymentMethod())
                    .setParameter(9, booking.getVnpayTxnRef())
                    .setParameter(10, sourceType)
                    .setParameter(11, booking.getCreatedByStaffId())
                    .setParameter(12, booking.getIdempotencyKey())
                    .setParameter(13, booking.getCustomer() != null ? booking.getCustomer().getCustomerId() : null)
                    .getSingleResult();
            Integer bookingId = idValue instanceof Number ? ((Number) idValue).intValue() : Integer.valueOf(idValue.toString());

            // 7. Toggle slot reservation flag ensuring visibility matching arrival proximity
            if (booking.getTargetTime().getTime() <= new Date().getTime() + 30L * 60L * 1000L) {
                em.createNativeQuery("UPDATE dbo.Parking_slot SET status = 'Reserved' WHERE slot_id = ?")
                        .setParameter(1, booking.getSlotId().getSlotId())
                        .executeUpdate();
            }
            em.getTransaction().commit();
            return bookingId.intValue();
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Keeps booking provenance compatible with CK_Booking_SourceType.
     * Customer classifications such as GUEST, ACCOUNT_LINKED, and MONTHLY_PASS
     * belong in their related records and must not be stored as source types.
     */
    static String normalizeSourceType(String sourceType) {
        if (sourceType == null) return "CUSTOMER";
        String normalized = sourceType.trim().toUpperCase(java.util.Locale.ROOT);
        if ("STAFF".equals(normalized) || "WALK_IN".equals(normalized)) return normalized;
        return "CUSTOMER";
    }

    /** Checks whether a license plate has a live booking overlapping the requested window. */
    public boolean hasVehicleConflict(String licensePlate, Date targetTime, Date departureTime) {
        EntityManager em = getEntityManager();
        try {
            Number count = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Booking WHERE "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(license_plate)),'-',''),' ',''),'.','')) = "
                    + "UPPER(REPLACE(REPLACE(REPLACE(LTRIM(RTRIM(?)),'-',''),' ',''),'.','')) "
                    + "AND LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND target_time < ? AND COALESCE(departure_time, DATEADD(hour, 2, target_time)) > ?")
                    .setParameter(1, licensePlate)
                    .setParameter(2, departureTime)
                    .setParameter(3, targetTime)
                    .getSingleResult();
            return count != null && count.longValue() > 0L;
        } finally {
            em.close();
        }
    }

    /**
     * Updates a booking VNPay transaction reference modifying payment tracking safely.
     *
     * @param bookingId booking identifier
     * @param txnRef transaction reference
     */
    public void updateTxnRef(int bookingId, String txnRef) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking != null) {
                booking.setVnpayTxnRef(txnRef);
            }
            em.getTransaction().commit();
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Finds a booking mapping requested payment transactions.
     * Evaluates {@link SQLCommands#PAYMENT_BOOKING_BY_TXN_REF}.
     *
     * @param txnRef transaction reference searching target
     * @return booking or null missing element
     */
    public Booking findByTxnRef(String txnRef) {
        EntityManager em = getEntityManager();
        try {
            List<Booking> rows = em.createQuery(SQLCommands.PAYMENT_BOOKING_BY_TXN_REF, Booking.class)
                    .setParameter("txnRef", txnRef)
                    .setMaxResults(1)
                    .getResultList();
            return rows.isEmpty() ? null : rows.get(0);
        } finally {
            em.close();
        }
    }

    /**
     * Cancels a booking breaking constraints releasing slot dependencies automatically.
     *
     * @param bookingId booking id
     * @param reason cancellation reason
     * @return true when successfully terminated
     */
    public boolean cancelBooking(int bookingId, String reason) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null) {
                em.getTransaction().rollback();
                return false;
            }
            booking.setStatus("canceled");
            booking.setCancellationReason(reason);
            if (booking.getSlotId() != null) {
                booking.getSlotId().setStatus("Empty");
            }
            em.getTransaction().commit();
            return true;
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Releases an unfinished VNPay attempt switching customer intention safely.
     *
     * @param booking booking being created replacing earlier flow
     * @return true triggering swap actions securely
     */
    public boolean releaseUnpaidVnpayRetryForCash(Booking booking) {
        return false;
    }

    /**
     * Retrieves all bookings with the associations required initializing ledger logic.
     * Evaluates {@link SQLCommands#BOOKING_LEDGER}.
     *
     * @return bookings ordered descending chronologically
     */
    public List<Booking> findBookingsForLedger() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(SQLCommands.BOOKING_LEDGER, Booking.class).getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Finds bookings matching string searches identifying customers effortlessly.
     * Evaluates {@link SQLCommands#BOOKING_TRACKING}.
     *
     * @param query an email address or license plate
     * @return matching elements sorted logically
     */
    public List<Booking> findBookingsForTracking(String query) {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(SQLCommands.BOOKING_TRACKING, Booking.class)
                    .setParameter("query", query)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Returns bookings owned by an authenticated customer account. Legacy
     * bookings created before customer_id was persisted are included only when
     * they are still unlinked and their email matches the account.
     */
    public List<Booking> findBookingsForCustomerAccount(Integer customerId, String email) {
        EntityManager em = getEntityManager();
        try {
            List<Integer> ids = em.createNativeQuery(
                    "SELECT DISTINCT b.booking_id FROM Booking b "
                    + "WHERE b.customer_id = ?1 "
                    + "OR (b.customer_id IS NULL AND LOWER(b.customer_email) = LOWER(?2)) "
                    + "OR (b.customer_id IS NULL AND EXISTS (SELECT 1 FROM Vehicle v WHERE v.customer_id = ?1 AND UPPER(REPLACE(REPLACE(REPLACE(v.license_plate, '-', ''), ' ', ''), '.', '')) = UPPER(REPLACE(REPLACE(REPLACE(b.license_plate, '-', ''), ' ', ''), '.', ''))))")
                    .setParameter(1, customerId)
                    .setParameter(2, email == null ? "" : email.trim())
                    .getResultList();
            if (ids == null || ids.isEmpty()) {
                return new java.util.ArrayList<Booking>();
            }
            return em.createQuery(
                    "SELECT DISTINCT b FROM Booking b "
                    + "JOIN FETCH b.slotId s JOIN FETCH s.areaId JOIN FETCH b.vehicleTypeId "
                    + "WHERE b.bookingId IN :ids "
                    + "ORDER BY b.targetTime DESC",
                    Booking.class)
                    .setParameter("ids", ids)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Retrieves a booking linking critical display dependencies optimizing UI presentation.
     * Evaluates {@link SQLCommands#BOOKING_DETAILS}.
     *
     * @param bookingId the specific identity searching
     * @return the resolved element rendering template views safely
     */
    public Booking findBookingDetails(Integer bookingId) {
        EntityManager em = getEntityManager();
        try {
            List<Booking> results = em.createQuery(SQLCommands.BOOKING_DETAILS, Booking.class)
                    .setParameter("bookingId", bookingId)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    /**
     * Marks an active booking as occupied toggling internal mapping rules concurrently.
     * Validates slot transition availability and enforces early-arrival policy.
     * Populates Ticket.expected_check_out_at from Booking.departure_time.
     *
     * @param bookingId the target tracking integer
     * @return operational abstraction evaluating success factors
     */
    public BookingOperationResult checkIn(Integer bookingId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"active".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_ACTIVE", "Booking is not active.");
            }

            // ── Early-arrival policy gate ────────────────────
            // Single source of truth: the admin "Early Check-In Window
            // (Minutes)" config (EARLY_CHECK_IN_MINUTES). Check-in is allowed
            // only when now >= target_time - window (boundary inclusive).
            Date now = new Date();
            int earlyMinutes = 30; // default
            try {
                String earlyStr = JpaFactory.getSystemConfigController()
                        .getValue("EARLY_CHECK_IN_MINUTES");
                if (earlyStr != null && !earlyStr.trim().isEmpty()) {
                    earlyMinutes = Math.max(0, Integer.parseInt(earlyStr.trim()));
                }
            } catch (Exception e) {
                // fallback to default 30
            }
            if (booking.getTargetTime() != null) {
                long diffMs = booking.getTargetTime().getTime() - now.getTime();
                long earlyWindowMs = earlyMinutes * 60L * 1000L;
                if (diffMs > earlyWindowMs) {
                    return rollback(em, "TOO_EARLY",
                            "Check-in opens " + earlyMinutes
                            + " minutes before the booked arrival time.");
                }
            }

            Parkingslot slot = booking.getSlotId();
            if (slot == null || !("reserved".equalsIgnoreCase(slot.getStatus())
                    || "empty".equalsIgnoreCase(slot.getStatus()))) {
                return rollback(em, "SLOT_UNAVAILABLE", "The assigned slot is unavailable.");
            }
            booking.setStatus("occupied");
            slot.setStatus("Occupied");

            // ── Populate Ticket.expected_check_out_at ────────
            if (booking.getDepartureTime() != null) {
                em.createNativeQuery(
                        "UPDATE dbo.Ticket SET expected_check_out_at = ? WHERE booking_id = ?")
                        .setParameter(1, booking.getDepartureTime())
                        .setParameter(2, bookingId)
                        .executeUpdate();
            }

            em.getTransaction().commit();
            return BookingOperationResult.success("Checked in successfully.", booking, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Completes an occupied booking mapping closure safely emptying slots.
     * REQUIRES payment to be in Verified status before checkout can proceed.
     *
     * @param bookingId the target mapping id
     * @return completion evaluation handling response wrappers
     */
    public BookingOperationResult checkOut(Integer bookingId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"occupied".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_OCCUPIED", "Booking is not currently checked in.");
            }

            // ── Payment verification gate ──────────────────────
            // No checkout path may bypass required payment verification.
            String paymentCheck = validatePaymentForCheckout(em, bookingId);
            if (paymentCheck != null) {
                return rollback(em, "PAYMENT_REQUIRED", paymentCheck);
            }

            booking.setStatus("completed");
            if (booking.getSlotId() != null) {
                booking.getSlotId().setStatus("Empty");
            }

            // ── Synchronize Ticket state on check-out ────────
            List<Ticket> tickets = em.createQuery(
                    "SELECT t FROM Ticket t WHERE t.bookingId = :bookingId ORDER BY t.ticketId DESC",
                    Ticket.class)
                    .setParameter("bookingId", bookingId)
                    .setMaxResults(1)
                    .getResultList();
            if (!tickets.isEmpty()) {
                Ticket ticket = tickets.get(0);
                ticket.setStatus("CHECKED_OUT");
                ticket.setCheckOutTime(new Date());
            }

            // ── Overstay flagging at checkout ───────────────
            em.createNativeQuery(
                    "UPDATE dbo.Booking "
                    + "SET overstay_minutes = DATEDIFF(minute, "
                    + "  COALESCE((SELECT TOP 1 expected_check_out_at FROM dbo.Ticket WHERE booking_id = ? ORDER BY ticket_id DESC), departure_time), "
                    + "  GETDATE()) "
                    + "WHERE booking_id = ? "
                    + "AND COALESCE((SELECT TOP 1 expected_check_out_at FROM dbo.Ticket WHERE booking_id = ? ORDER BY ticket_id DESC), departure_time) < GETDATE()")
                    .setParameter(1, bookingId)
                    .setParameter(2, bookingId)
                    .setParameter(3, bookingId)
                    .executeUpdate();

            em.getTransaction().commit();
            return BookingOperationResult.success("Checked out successfully.", booking, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Marks the pending cash payment of an occupied booking as verified so
     * that checkout can proceed. Non-cash payments are rejected to avoid
     * bypassing the payment gateway.
     *
     * @param bookingId the booking whose cash payment should be confirmed
     * @param staffId the staff member collecting the cash (may be null)
     * @return result wrapper indicating success or the blocking reason
     */
    public BookingOperationResult markCashPaymentReceived(Integer bookingId, Integer staffId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"occupied".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_OCCUPIED", "Booking is not currently checked in.");
            }
            String method = booking.getPaymentMethod();
            if (method == null || !"cash".equalsIgnoreCase(method.trim())) {
                return rollback(em, "NOT_CASH_PAYMENT", "Payment confirmation is only available for cash bookings.");
            }

            List<dto.Ticket> tickets = em.createQuery(
                    "SELECT t FROM Ticket t WHERE t.bookingId = :bookingId ORDER BY t.ticketId DESC",
                    dto.Ticket.class)
                    .setParameter("bookingId", bookingId)
                    .setMaxResults(1)
                    .getResultList();
            if (tickets.isEmpty()) {
                return rollback(em, "TICKET_NOT_FOUND", "No ticket found for this booking.");
            }
            int ticketId = tickets.get(0).getTicketId();

            List<dto.Payment> payments = em.createQuery(
                    "SELECT p FROM Payment p WHERE p.ticketId.ticketId = :ticketId ORDER BY p.paymentId DESC",
                    dto.Payment.class)
                    .setParameter("ticketId", ticketId)
                    .setMaxResults(1)
                    .getResultList();
            if (payments.isEmpty()) {
                return rollback(em, "PAYMENT_NOT_FOUND", "No payment record found for this booking.");
            }

            dto.Payment payment = payments.get(0);
            if (!utils.PaymentStatus.fromDb(payment.getStatus()).allowsCheckout()) {
                payment.setStatus("Verified");
                payment.setPaymentTime(new Date());
                payment.setVerificationTime(new Date());
                payment.setCollectedAmount(payment.getFinalAmount() != null
                        ? payment.getFinalAmount() : payment.getAmount());
                payment.setNote("Manual checkout payment verified");
                if (staffId != null) {
                    dto.Staff staff = em.find(dto.Staff.class, staffId);
                    payment.setCollectedByStaffId(staff);
                    payment.setVerifiedByStaffId(staff);
                }
            }
            em.getTransaction().commit();
            return BookingOperationResult.success("Payment verified successfully.", booking, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Validates that the payment associated with a booking's ticket
     * is in a state that allows checkout. Returns null on success
     * or an error message on failure.
     */
    private String validatePaymentForCheckout(EntityManager em, Integer bookingId) {
        try {
            // Find the ticket for this booking
            List<dto.Ticket> tickets = em.createQuery(
                    "SELECT t FROM Ticket t WHERE t.bookingId = :bookingId ORDER BY t.ticketId DESC",
                    dto.Ticket.class)
                    .setParameter("bookingId", bookingId)
                    .setMaxResults(1)
                    .getResultList();
            if (tickets.isEmpty()) {
                return "No ticket found for this booking.";
            }
            dto.Ticket ticket = tickets.get(0);

            // If an active monthly pass is associated and has not expired while the vehicle was inside, waive fee and authorize checkout
            if (ticket.getMonthlyPass() != null && "ACTIVE".equalsIgnoreCase(ticket.getMonthlyPass().getStatus())
                    && ticket.getMonthlyPass().getEndDate() != null && ticket.getMonthlyPass().getEndDate().after(new java.util.Date())) {
                return null;
            }

            // Find the payment for this ticket (required if no monthly pass, or if monthly pass expired mid-parking)
            List<dto.Payment> payments = em.createQuery(
                    "SELECT p FROM Payment p WHERE p.ticketId.ticketId = :ticketId ORDER BY p.paymentId DESC",
                    dto.Payment.class)
                    .setParameter("ticketId", ticket.getTicketId())
                    .setMaxResults(1)
                    .getResultList();
            if (payments.isEmpty()) {
                return "No payment record exists for this ticket. Payment must be Verified before checkout.";
            }

            dto.Payment payment = payments.get(0);
            utils.PaymentStatus status = utils.PaymentStatus.fromDb(payment.getStatus());
            if (!status.allowsCheckout()) {
                return "Payment must be Verified before checkout. Current status: "
                        + status.getDbValue() + ".";
            }
            return null; // OK
        } catch (RuntimeException e) {
            return "Unable to verify payment status: " + e.getMessage();
        }
    }

    /**
     * Moves an occupied booking mapping internal logic switching slots securely.
     * Guards availability preventing impossible physical placements actively.
     *
     * @param bookingId tracked element transitioning states
     * @param newSlotId destination shifting layout placement
     * @param reason staff message detailing move justification
     * @return structured evaluation summarizing swap events
     */
    public BookingOperationResult relocate(Integer bookingId, Integer newSlotId, String reason) {
        return relocate(bookingId, newSlotId, reason, null, null);
    }

    /**
     * Moves a booking to another slot and records the staff-selected reason.
     * Accepts both {@code occupied} (vehicle already inside) and {@code active}
     * (vehicle not yet checked in) bookings so the gate scanner can relocate
     * problem slots before check-in.
     *
     * @param bookingId tracked booking
     * @param newSlotId destination slot
     * @param reason staff-selected relocate reason (required)
     * @param staffId staff performing the action (may be null)
     * @return structured evaluation summarizing the swap
     */
    public BookingOperationResult relocate(Integer bookingId, Integer newSlotId, String reason, Integer staffId) {
        return relocate(bookingId, newSlotId, reason, staffId, null);
    }

    /**
     * Moves a booking to another slot and records the staff-selected reason.
     * When {@code vehicleTypeId} is supplied (e.g. the staff corrected an
     * "Incorrect Vehicle Type" or "Vehicle does not fit the slot" situation),
     * the booking's vehicle type is updated before the slot is changed so the
     * destination and all later operations match the actual vehicle.
     *
     * @param bookingId tracked booking
     * @param newSlotId destination slot
     * @param reason staff-selected relocate reason (required)
     * @param staffId staff performing the action (may be null)
     * @param vehicleTypeId corrected vehicle type id (may be null)
     * @return structured evaluation summarizing the swap
     */
    public BookingOperationResult relocate(Integer bookingId, Integer newSlotId, String reason,
            Integer staffId, Integer vehicleTypeId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            Parkingslot destination = em.find(Parkingslot.class, newSlotId);
            if (booking == null || !("occupied".equalsIgnoreCase(booking.getStatus())
                    || "active".equalsIgnoreCase(booking.getStatus()))) {
                return rollback(em, "BOOKING_NOT_RELOCATABLE", "Booking is not in a relocatable state.");
            }
            if (destination == null || !"empty".equalsIgnoreCase(destination.getStatus()) || Boolean.FALSE.equals(destination.getIsActive())) {
                return rollback(em, "SLOT_UNAVAILABLE", "The destination slot is unavailable.");
            }
            // Check overlap on destination slot for the booking duration
            Date winStart = booking.getTargetTime() != null ? booking.getTargetTime() : new Date();
            Date winEnd = booking.getDepartureTime() != null ? booking.getDepartureTime() : new Date(System.currentTimeMillis() + 2 * 3600 * 1000L);
            Number destinationOverlaps = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Booking b "
                    + "WHERE b.slot_id = ?1 AND b.booking_id <> ?2 "
                    + "AND LOWER(LTRIM(RTRIM(b.status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND b.target_time < ?3 AND COALESCE(b.departure_time, DATEADD(hour, 2, b.target_time)) > ?4")
                    .setParameter(1, newSlotId)
                    .setParameter(2, bookingId)
                    .setParameter(3, winEnd)
                    .setParameter(4, winStart)
                    .getSingleResult();
            if (destinationOverlaps != null && destinationOverlaps.intValue() > 0) {
                return rollback(em, "SLOT_CONFLICT", "The destination slot has an overlapping reservation during this session.");
            }
            if (vehicleTypeId != null) {
                Vehicletype vehicleType = em.find(Vehicletype.class, vehicleTypeId);
                if (vehicleType == null) {
                    return rollback(em, "INVALID_VEHICLE_TYPE", "The selected vehicle type is invalid.");
                }
                booking.setVehicleTypeId(vehicleType);
            }
            boolean wasOccupied = "occupied".equalsIgnoreCase(booking.getStatus());
            Parkingslot oldSlot = booking.getSlotId();
            String oldSlotCode = oldSlot == null ? "" : oldSlot.getSlotCode();
            if (oldSlot != null) {
                String oldStatus = oldSlot.getStatus();
                boolean bookingOwnsOldSlot = wasOccupied && "occupied".equalsIgnoreCase(oldStatus);
                boolean bookingHeldReservation = !wasOccupied && "reserved".equalsIgnoreCase(oldStatus);
                if (bookingOwnsOldSlot || bookingHeldReservation) {
                    oldSlot.setStatus("Empty");
                }
            }
            destination.setStatus(wasOccupied ? "Occupied" : "Reserved");
            booking.setSlotId(destination);
            booking.setEditReason(reason);
            insertRelocateParkingLog(em, bookingId, staffId, reason);
            em.getTransaction().commit();
            return BookingOperationResult.success("Vehicle relocated successfully.", booking, oldSlotCode);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Best-effort audit trail of a slot relocation into Parking_log. The
     * authoritative audit remains Audit_log (written by the controller).
     */
    private void insertRelocateParkingLog(EntityManager em, int bookingId, Integer staffId, String reason) {
        if (staffId == null) {
            return;
        }
        try {
            em.createNativeQuery(
                    "INSERT INTO dbo.Parking_log (ticket_id, staff_id, action, action_time, note) "
                    + "SELECT TOP 1 t.ticket_id, ?1, 'RELOCATE', SYSDATETIME(), ?2 "
                    + "FROM dbo.Ticket t WHERE t.booking_id = ?3 ORDER BY t.ticket_id DESC")
                    .setParameter(1, staffId)
                    .setParameter(2, reason == null ? "" : reason)
                    .setParameter(3, bookingId)
                    .executeUpdate();
        } catch (RuntimeException ignored) {
            // Parking_log write is best-effort; Audit_log remains authoritative.
        }
    }

    /**
     * Approves a pending booking activating target configurations seamlessly.
     *
     * @param bookingId the identifier evaluating rule limits
     * @return state transition result reporting execution outcomes
     */
    public BookingOperationResult approve(Integer bookingId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"pending-approval".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_PENDING", "Booking is not awaiting approval.");
            }
            Parkingslot slot = booking.getSlotId();
            if (slot == null || !"empty".equalsIgnoreCase(slot.getStatus())) {
                return rollback(em, "SLOT_UNAVAILABLE", "The assigned slot is unavailable.");
            }
            booking.setStatus("active");
            slot.setStatus("Reserved");
            em.getTransaction().commit();
            return BookingOperationResult.success("Booking approved and reserved.", booking, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Updates a booking license plate rejecting identical mapping strings securely.
     *
     * @param bookingId evaluation tracker targeting replacement strings
     * @param licensePlate textual replacement string mapping vehicle identifiers
     * @param reason explanatory audit tracking motivation
     * @return modification wrapper resolving UI responses
     */
    public BookingOperationResult changeLicensePlate(Integer bookingId, String licensePlate, String reason) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !"active".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_ACTIVE", "Booking is not active and cannot change vehicle.");
            }
            if (licensePlate.equalsIgnoreCase(booking.getLicensePlate())) {
                return rollback(em, "UNCHANGED", "New license plate must differ from the registered plate.");
            }
            booking.setLicensePlate(licensePlate);
            booking.setEditReason(reason);
            em.getTransaction().commit();
            return BookingOperationResult.success("License plate updated.", booking, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Changes an active booking vehicle type extracting dependencies dynamically.
     * Evaluates {@link SQLCommands#VEHICLE_TYPE_BY_NAME}.
     *
     * @param bookingId mapping tracking string evaluating logic conditions
     * @param vehicleTypeName classification mapping search parameter
     * @param reason administrative tracking justification string
     * @return logic wrapper confirming internal state shifts
     */
    public BookingOperationResult changeVehicleType(Integer bookingId, String vehicleTypeName, String reason) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            List<Vehicletype> types = em.createQuery(SQLCommands.VEHICLE_TYPE_BY_NAME, Vehicletype.class)
                    .setParameter("typeName", vehicleTypeName)
                    .getResultList();
            if (booking == null || !"active".equalsIgnoreCase(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_ACTIVE", "Booking is not active and cannot change vehicle type.");
            }
            if (types.isEmpty()) {
                return rollback(em, "VEHICLE_TYPE_NOT_FOUND", "The requested vehicle type does not exist.");
            }
            Vehicletype oldType = booking.getVehicleTypeId();
            booking.setVehicleTypeId(types.get(0));
            booking.setEditReason(reason);
            em.getTransaction().commit();
            return BookingOperationResult.success("Vehicle type updated.", booking, oldType);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Cancels a cancellable booking breaking references securely restoring capacity.
     *
     * @param bookingId tracked element transitioning states safely
     * @param reason operator evaluation message preserving action intents
     * @return logic handling structure tracking results
     */
    public BookingOperationResult cancel(Integer bookingId, String reason) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !isCancellable(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_CANCELLABLE", "Booking is not cancellable.");
            }
            booking.setStatus("cancelled");
            booking.setCancellationReason(reason);
            if (booking.getSlotId() != null && "reserved".equalsIgnoreCase(booking.getSlotId().getStatus())) {
                booking.getSlotId().setStatus("Empty");
            }
            em.getTransaction().commit();
            return BookingOperationResult.success("Booking cancelled successfully.", booking, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Customer self-cancellations incorporating financial logic evaluating refund percentages.
     * Updates the booking, releases the slot, and registers a refund exception.
     * Adjusts mapping payment final amounts generating proper revenue reporting.
     *
     * @param bookingId mapping tracking target id
     * @param refundPercentage mathematical calculation constraint setting limits
     * @return logical structuring indicating cancellation validity
     */
    public BookingOperationResult customerCancel(Integer bookingId, double refundPercentage) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !isCancellable(booking.getStatus())) {
                return rollback(em, "BOOKING_NOT_CANCELLABLE", "Booking is not cancellable.");
            }
            booking.setStatus("cancelled");
            booking.setCancellationReason("Customer self-cancellation");
            // Sweep dependent items guaranteeing clean workflow shutdown
            em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                    .setParameter("bookingId", bookingId)
                    .executeUpdate();
            releaseExpiredBookingSlot(em, booking);

            BigDecimal originalAmount = BigDecimal.ZERO;
            BigDecimal refundAmount = BigDecimal.ZERO;
            BigDecimal retainedAmount = BigDecimal.ZERO;
            String refundStatus = "not_applicable";
            int effectiveRefundPercentage = 0;

            // Probe target payment associations ensuring valid refund derivations
            Ticket ticket = null;
            try {
                ticket = em.createQuery("SELECT t FROM Ticket t WHERE t.bookingId = :bookingId ORDER BY t.ticketId DESC", Ticket.class)
                        .setParameter("bookingId", bookingId)
                        .setMaxResults(1)
                        .getSingleResult();
            } catch (Exception ignored) {
                // Ignore missing relationships safely
            }

            if (ticket != null && ticket.getPayment() != null) {
                Payment payment = ticket.getPayment();
                originalAmount = payment.getFinalAmount() == null ? BigDecimal.ZERO : payment.getFinalAmount();
                
                // Assess potential reimbursement conditions mapping criteria strictly
                if (utils.ParkingExceptionPolicy.isVnpayMethod(booking.getPaymentMethod())
                        && utils.ParkingExceptionPolicy.isCheckoutPaymentSettled(payment.getStatus())
                        && originalAmount.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal pct = BigDecimal.valueOf(refundPercentage);
                    refundAmount = originalAmount.multiply(pct).setScale(2, java.math.RoundingMode.HALF_UP);
                    // Defensive guard: a 0% configured tier must never write a
                    // phantom refund row or zero out the payment final amount.
                    if (refundAmount.compareTo(BigDecimal.ZERO) > 0) {
                        retainedAmount = originalAmount.subtract(refundAmount).setScale(2, java.math.RoundingMode.HALF_UP);
                        refundStatus = "pending_review";
                        effectiveRefundPercentage = (int) Math.round(refundPercentage * 100);

                        // Reconcile underlying ledger items modifying financial reality
                        payment.setFinalAmount(retainedAmount);
                        payment.setNote((payment.getNote() == null ? "" : payment.getNote() + " | ")
                                + "Customer cancelled with " + (int)(refundPercentage * 100) + "% refund. Refunded: "
                                + refundAmount + " VND. Retained: " + retainedAmount + " VND.");

                        // Embed review items tracking administrative overrides systematically
                        Refundexception exception = new Refundexception();
                        exception.setBookingId(booking);
                        exception.setTicketId(ticket);
                        exception.setPaymentId(payment);
                        exception.setCustomerName(booking.getCustomerName());
                        exception.setCustomerEmail(booking.getCustomerEmail());
                        exception.setLicensePlate(booking.getLicensePlate());
                        exception.setPaymentMethod(booking.getPaymentMethod());
                        exception.setOriginalAmount(originalAmount);
                        exception.setRefundAmount(refundAmount);
                        exception.setRefundReason("Customer refunded before arrival time (" + (int)(refundPercentage * 100) + "% refund)");
                        exception.setExceptionType("customer_cancellation");
                        exception.setStatus("pending_review");
                        exception.setRetryCount(0);
                        exception.setCreatedAt(new Date());
                        exception.setUpdatedAt(new Date());
                        exception.setExceptionCategory("refund");
                        exception.setTitle("Refund of booking #" + bookingId);
                        exception.setDescription("Customer cancelled booking #" + bookingId + " before arrival with " + (int)(refundPercentage * 100) + "% refund.");
                        exception.setPriority("medium");

                        em.persist(exception);
                    }
                }
            }

            em.getTransaction().commit();
            return BookingOperationResult.success("Booking cancelled successfully.", booking,
                    new CustomerCancellationSummary(originalAmount, refundAmount, retainedAmount,
                            effectiveRefundPercentage, refundStatus));
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Returns the newest recorded customer-cancellation refund ensuring interface transparency.
     * 
     * @param bookingId internal tracking representation
     * @return logic formulation packaging summary outcomes
     */
    public CustomerCancellationSummary findCustomerCancellationSummary(Integer bookingId) {
        EntityManager em = getEntityManager();
        try {
            List<Refundexception> rows = em.createQuery(
                    "SELECT r FROM Refundexception r WHERE r.bookingId.bookingId = :bookingId "
                    + "AND r.exceptionType = 'customer_cancellation' ORDER BY r.createdAt DESC",
                    Refundexception.class)
                    .setParameter("bookingId", bookingId)
                    .setMaxResults(1)
                    .getResultList();
            if (rows.isEmpty()) return null;
            Refundexception row = rows.get(0);
            BigDecimal original = row.getOriginalAmount() == null ? BigDecimal.ZERO : row.getOriginalAmount();
            BigDecimal refund = row.getRefundAmount() == null ? BigDecimal.ZERO : row.getRefundAmount();
            int percentage = original.compareTo(BigDecimal.ZERO) == 0 ? 0
                    : refund.multiply(BigDecimal.valueOf(100)).divide(original, 0, java.math.RoundingMode.HALF_UP).intValue();
            return new CustomerCancellationSummary(original, refund, original.subtract(refund), percentage, row.getStatus());
        } finally {
            em.close();
        }
    }

    /**
     * Updates booking assignment verifying collision risks managing capacity explicitly.
     * Evaluates complex validation queries evaluating temporal constraints actively.
     *
     * @param bookingId the target tracker being manipulated safely
     * @param customerName customer display name replacement
     * @param customerEmail customer email replacement
     * @param licensePlate textual replacement string mapping items
     * @param vehicleTypeId configuration matching object constraints
     * @param slotId destination selection mapping physical layout
     * @param targetTime requested chronological start boundary
     * @param departureTime requested chronological end boundary
     * @param reason logging clarification string mapping operator motives
     * @return logical operation wrapper communicating success
     */
    public BookingOperationResult updateBooking(Integer bookingId, String customerName,
            String customerEmail, String licensePlate, Integer vehicleTypeId, Integer slotId, Date targetTime,
            Date departureTime, String reason) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            Parkingslot slot = em.find(Parkingslot.class, slotId);
            Vehicletype type = em.find(Vehicletype.class, vehicleTypeId);
            if (booking == null || slot == null || type == null) {
                return rollback(em, "NOT_FOUND", "Booking, slot, or vehicle type was not found.");
            }
            // Defend capacity limits eliminating scheduling conflicts definitively
            if (hasSlotConflict(em, bookingId, slotId, targetTime, departureTime)) {
                return rollback(em, "SLOT_CONFLICT", "The selected slot has a conflicting booking.");
            }
            Parkingslot oldSlot = booking.getSlotId();
            booking.setCustomerName(customerName);
            booking.setCustomerEmail(customerEmail);
            booking.setLicensePlate(licensePlate);
            booking.setVehicleTypeId(type);
            booking.setSlotId(slot);
            booking.setTargetTime(targetTime);
            booking.setDepartureTime(departureTime);
            booking.setEditReason(reason);
            
            // Adjust placement transitions updating physical layout mapping visually
            if ("active".equalsIgnoreCase(booking.getStatus())) {
                if (oldSlot != null && !oldSlot.equals(slot) && "reserved".equalsIgnoreCase(oldSlot.getStatus())) {
                    oldSlot.setStatus("Empty");
                }
                slot.setStatus("Reserved");
            }
            em.getTransaction().commit();
            return BookingOperationResult.success("Booking updated successfully.", booking, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Deletes a finalized booking eliminating table clutter preserving constraints strictly.
     * 
     * @param bookingId primary indicator finding specific database row
     * @return wrapper indicating termination outcome
     */
    public BookingOperationResult removeCompletedBooking(Integer bookingId) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Booking booking = em.find(Booking.class, bookingId);
            if (booking == null || !("completed".equalsIgnoreCase(booking.getStatus())
                    || "cancelled".equalsIgnoreCase(booking.getStatus())
                    || "canceled".equalsIgnoreCase(booking.getStatus())
                    || "expired".equalsIgnoreCase(booking.getStatus()))) {
                return rollback(em, "BOOKING_NOT_REMOVABLE", "Only completed, cancelled, or expired bookings can be removed.");
            }
            em.remove(booking);
            em.getTransaction().commit();
            return BookingOperationResult.success("Booking removed from history.", null, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Expires active bookings crossing critical duration boundaries releasing capacities.
     * Evaluates {@link SQLCommands#BOOKING_NO_SHOW_CANDIDATES} filtering stragglers systematically.
     *
     * @param cutoff deadline measuring failure condition limits
     * @param reason administrative string noting execution details
     * @return modification total resolving affected row quantities
     */
    public int expireNoShowBookings(Date cutoff, String reason) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            List<Booking> candidates = em.createQuery(SQLCommands.BOOKING_NO_SHOW_CANDIDATES, Booking.class)
                    .setParameter("cutoff", cutoff)
                    .getResultList();
            for (Booking booking : candidates) {
                booking.setStatus("expired");
                booking.setCancellationReason(reason);
                em.createQuery(SQLCommands.CANCEL_UNUSED_TICKETS_FOR_BOOKING)
                        .setParameter("bookingId", booking.getBookingId())
                        .executeUpdate();
                releaseExpiredBookingSlot(em, booking);
            }
            em.getTransaction().commit();
            return candidates.size();
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Tracks vehicle parking lengths documenting violations systematically.
     * Uses COALESCE(Ticket.expected_check_out_at, Booking.departure_time) for
     * accurate overstay calculation. Updates all occupied+overdue bookings.
     *
     * @param now current chronological position checking limits
     * @return calculation result resolving total flagged instances
     */
    public int markOverstayBookings(Date now) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            // Use native SQL to join Ticket for expected_check_out_at
            int updated = em.createNativeQuery(
                    "UPDATE b "
                    + "SET overstay_minutes = DATEDIFF(minute, "
                    + "  COALESCE(t.expected_check_out_at, b.departure_time), "
                    + "  GETDATE()), "
                    + "  overstay_penalty = 0 "
                    + "FROM dbo.Booking b "
                    + "JOIN dbo.Ticket t ON t.booking_id = b.booking_id "
                    + "WHERE LOWER(LTRIM(RTRIM(b.status))) = 'occupied' "
                    + "AND LOWER(LTRIM(RTRIM(t.status))) IN ('active', 'checked_in') "
                    + "AND COALESCE(t.expected_check_out_at, b.departure_time) < GETDATE() "
                    + "AND (b.overstay_minutes = 0 "
                    + "  OR DATEDIFF(minute, COALESCE(t.expected_check_out_at, b.departure_time), GETDATE()) > b.overstay_minutes)")
                    .executeUpdate();
            em.getTransaction().commit();
            return updated;
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Releases physical capacity checking global overlapping obligations reliably.
     * Evaluates {@link SQLCommands#OTHER_LIVE_BOOKINGS_FOR_SLOT}.
     *
     * @param em ongoing mapping transaction controlling modifications safely
     * @param booking original tracking object shifting statuses correctly
     */
    private void releaseExpiredBookingSlot(EntityManager em, Booking booking) {
        Parkingslot slot = booking.getSlotId();
        if (slot == null || !"reserved".equalsIgnoreCase(slot.getStatus())) {
            return;
        }
        Number liveBookings = (Number) em.createNativeQuery(
                "SELECT COUNT(1) FROM dbo.Booking WHERE slot_id = ?1 "
                + "AND booking_id <> ?2 "
                + "AND LOWER(LTRIM(RTRIM(status))) IN ('active', 'occupied', 'pending-approval', 'needs-review') "
                + "AND target_time <= DATEADD(minute, 30, GETDATE())")
                .setParameter(1, slot.getSlotId())
                .setParameter(2, booking.getBookingId())
                .getSingleResult();
        if (liveBookings == null || liveBookings.intValue() == 0) {
            slot.setStatus("Empty");
        }
    }

    /**
     * Investigates mapping conflicts avoiding overlapping timing intervals strictly.
     * Evaluates {@link SQLCommands#BOOKING_SLOT_CONFLICT}.
     *
     * @param em mapping component controlling query actions
     * @param bookingId tracked target circumventing duplicate logic properly
     * @param slotId location searching mapping matches logically
     * @param targetTime opening bound verifying spacing limits
     * @param departureTime closing bound verifying spacing limits
     * @return truth logic indicating problematic constraint collisions
     */
    private boolean hasSlotConflict(EntityManager em, Integer bookingId, Integer slotId,
            Date targetTime, Date departureTime) {
        Long count = em.createQuery(SQLCommands.BOOKING_SLOT_CONFLICT, Long.class)
                .setParameter("bookingId", bookingId)
                .setParameter("slotId", slotId)
                .setParameter("targetTime", targetTime)
                .setParameter("departureTime", departureTime)
                .getSingleResult();
        return count != null && count.longValue() > 0L;
    }

    /**
     * Maps textual statuses calculating legal transitions systematically.
     *
     * @param status original configuration text mapping validity properly
     * @return truth flag identifying executable workflows correctly
     */
    private boolean isCancellable(String status) {
        return "active".equalsIgnoreCase(status) || "confirmed".equalsIgnoreCase(status)
                || "pending-approval".equalsIgnoreCase(status) || "needs-review".equalsIgnoreCase(status);
    }

    /**
     * Determines whether a booking is eligible for reschedule.
     * Only 'active' and 'pending-approval' bookings can be rescheduled.
     *
     * @param status the current booking status
     * @return true if the booking can be rescheduled
     */
    private boolean isReschedulable(String status) {
        return "active".equalsIgnoreCase(status)
                || "pending-approval".equalsIgnoreCase(status);
    }

    /**
     * Reschedules an existing booking to a new time slot.
     * Cancels the old booking and creates a new one linked via rescheduled_from_id,
     * all within a single transaction. Re-runs overlap check to prevent conflicts.
     *
     * @param oldBookingId the booking to reschedule
     * @param newSlotId the new slot (can be same as old)
     * @param newTargetTime the new arrival time
     * @param newDepartureTime the new departure time
     * @param reason staff justification
     * @return BookingOperationResult with the new booking ID on success
     */
    public BookingOperationResult rescheduleBooking(int oldBookingId, int newSlotId,
            Date newTargetTime, Date newDepartureTime, String reason) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();

            // 1. Lock and validate old booking
            Booking old = em.find(Booking.class, oldBookingId);
            if (old == null || !isReschedulable(old.getStatus())) {
                return rollback(em, "BOOKING_NOT_RESCHEDULABLE",
                        "Booking is not eligible for reschedule.");
            }

            // 2. Re-run overlap check excluding the old booking
            int bufferMinutes = 5;
            try {
                String bufStr = JpaFactory.getSystemConfigController()
                        .getValue("BOOKING_TURNAROUND_BUFFER_MINUTES");
                if (bufStr != null && !bufStr.trim().isEmpty()) {
                    bufferMinutes = Math.max(0, Integer.parseInt(bufStr.trim()));
                }
            } catch (Exception e) {
                // fallback
            }
            Number conflicts = (Number) em.createNativeQuery(
                    "SELECT COUNT(1) FROM dbo.Booking WITH (UPDLOCK, HOLDLOCK) WHERE slot_id = ? "
                    + "AND booking_id <> ? "
                    + "AND LOWER(LTRIM(RTRIM(status))) IN ('active','occupied','pending-approval','needs-review') "
                    + "AND target_time < DATEADD(minute, ?, ?) "
                    + "AND DATEADD(minute, -?, ?) < COALESCE(departure_time, DATEADD(hour, 2, target_time))")
                    .setParameter(1, newSlotId)
                    .setParameter(2, oldBookingId)
                    .setParameter(3, bufferMinutes)
                    .setParameter(4, newDepartureTime)
                    .setParameter(5, bufferMinutes)
                    .setParameter(6, newTargetTime)
                    .getSingleResult();
            if (conflicts != null && conflicts.longValue() > 0L) {
                return rollback(em, "SLOT_CONFLICT",
                        "The new time conflicts with an existing booking on this slot.");
            }

            // 3. Mark old booking canceled with reschedule reason
            old.setStatus("canceled");
            old.setCancellationReason("Rescheduled: " + (reason != null ? reason : ""));
            if (old.getSlotId() != null
                    && "Reserved".equalsIgnoreCase(old.getSlotId().getStatus())) {
                old.getSlotId().setStatus("Empty");
            }

            // 4. Create new booking linked to old
            Booking neu = new Booking();
            neu.setCustomerName(old.getCustomerName());
            neu.setCustomerEmail(old.getCustomerEmail());
            neu.setLicensePlate(old.getLicensePlate());
            neu.setVehicleTypeId(old.getVehicleTypeId());
            if (newSlotId == old.getSlotId().getSlotId()) {
                neu.setSlotId(old.getSlotId());
            } else {
                Parkingslot newSlot = em.find(Parkingslot.class, newSlotId);
                neu.setSlotId(newSlot);
            }
            neu.setTargetTime(newTargetTime);
            neu.setDepartureTime(newDepartureTime);
            neu.setCreatedAt(new Date());
            neu.setStatus("active");
            neu.setPaymentMethod(old.getPaymentMethod());
            neu.setSourceType(old.getSourceType() != null ? old.getSourceType() : "CUSTOMER");
            neu.setRescheduledFromId(oldBookingId);
            if (old.getCustomer() != null) {
                neu.setCustomer(old.getCustomer());
            }
            neu.setRefundexceptionList(new java.util.ArrayList<Refundexception>());
            em.persist(neu);

            em.getTransaction().commit();
            return BookingOperationResult.success(
                    "Booking rescheduled successfully. New booking: " + neu.getBookingId(),
                    neu, null);
        } catch (RuntimeException exception) {
            rollbackIfActive(em);
            throw exception;
        } finally {
            em.close();
        }
    }

    /**
     * Simplifies transaction errors generating formatted response models cleanly.
     *
     * @param em affected framework orchestrating database interaction properly
     * @param code error grouping label identifying issues mechanically
     * @param message human reading text indicating operational outcomes logically
     * @return bundled interface object handling controller responses accurately
     */
    private BookingOperationResult rollback(EntityManager em, String code, String message) {
        rollbackIfActive(em);
        return BookingOperationResult.failure(code, message);
    }

    /**
     * Checks ongoing operational boundaries releasing locks terminating routines correctly.
     *
     * @param em target environment manager handling transaction mappings
     */
    private void rollbackIfActive(EntityManager em) {
        if (em.getTransaction().isActive()) {
            em.getTransaction().rollback();
        }
    }

    /* ── Staff dashboard queries ───────────────────────── */

    /**
     * Returns tracking counts visualizing facility loading metrics logically.
     * Evaluates {@link utils.SQLCommands#STAFF_DASHBOARD_VEHICLE_TYPE_COUNTS}.
     *
     * @return object mappings grouping analytical classifications effectively
     */
    public List<Object[]> getVehicleTypeCounts() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(constants.SQLCommands.STAFF_DASHBOARD_VEHICLE_TYPE_COUNTS, Object[].class)
                .getResultList();
        } finally {
            em.close();
        }
    }

    /** 
     * Output structure decoupling service layers hiding database specifics gracefully.
     */
    public static final class BookingOperationResult {
        private final boolean success;
        private final String code;
        private final String message;
        private final Booking booking;
        private final Object previousValue;

        private BookingOperationResult(boolean success, String code, String message,
                Booking booking, Object previousValue) {
            this.success = success;
            this.code = code;
            this.message = message;
            this.booking = booking;
            this.previousValue = previousValue;
        }

        public boolean isSuccess() { return success; }
        public String getCode() { return code; }
        public String getMessage() { return message; }
        public Booking getBooking() { return booking; }
        public Object getPreviousValue() { return previousValue; }

        public static BookingOperationResult success(String message, Booking booking, Object previousValue) {
            return new BookingOperationResult(true, null, message, booking, previousValue);
        }

        public static BookingOperationResult failure(String code, String message) {
            return new BookingOperationResult(false, code, message, null, null);
        }
    }

    /** 
     * Finalized mathematical outcome structuring refund interactions reliably.
     */
    public static final class CustomerCancellationSummary {
        private final BigDecimal originalAmount;
        private final BigDecimal refundAmount;
        private final BigDecimal retainedAmount;
        private final int refundPercentage;
        private final String refundStatus;

        public CustomerCancellationSummary(BigDecimal originalAmount, BigDecimal refundAmount,
                BigDecimal retainedAmount, int refundPercentage, String refundStatus) {
            this.originalAmount = originalAmount == null ? BigDecimal.ZERO : originalAmount;
            this.refundAmount = refundAmount == null ? BigDecimal.ZERO : refundAmount;
            this.retainedAmount = retainedAmount == null ? BigDecimal.ZERO : retainedAmount;
            this.refundPercentage = refundPercentage;
            this.refundStatus = refundStatus == null ? "" : refundStatus;
        }

        public BigDecimal getOriginalAmount() { return originalAmount; }
        public BigDecimal getRefundAmount() { return refundAmount; }
        public BigDecimal getRetainedAmount() { return retainedAmount; }
        public int getRefundPercentage() { return refundPercentage; }
        public String getRefundStatus() { return refundStatus; }
    }
}
