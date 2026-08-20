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
import java.util.Date;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Root;
import dto.Ticket;
import java.util.ArrayList;
import java.util.List;
import dto.Parkinglog;
import dto.Refundexception;
import dto.Auditlog;
import dto.Staff;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import utils.JpaFactory;
import constants.SQLCommands;

/**
 * Controller class for managing Staff entities via JPA.
 * Responsible for overseeing database transactions concerning staff accounts, 
 * authentication verification, roles, profiles, and associated relationships (e.g. audit logs).
 *
 * @author Walter Otter
 */
public class StaffJpaController implements Serializable {

    public StaffJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    /**
     * Initializes a new EntityManager from the factory.
     * Starts the persistence context required for executing JPA operations.
     *
     * @return the newly instantiated EntityManager
     */
    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    /* ── Core CRUD Operations ───────────────────────── */

    /**
     * Persists a new Staff entity into the database.
     * Manages relationships with Ticket, Parkinglog, Refundexception, and Auditlog to ensure data consistency.
     *
     * @param staff the new entity to persist
     * @throws PreexistingEntityException if the Staff entity already exists
     * @throws Exception if an issue arises during persistence
     */
    public void create(Staff staff) throws PreexistingEntityException, Exception {
        // Initialize dependent lists to prevent null references during association mapping
        if (staff.getTicketList() == null) {
            staff.setTicketList(new ArrayList<Ticket>());
        }
        if (staff.getTicketList1() == null) {
            staff.setTicketList1(new ArrayList<Ticket>());
        }
        if (staff.getParkinglogList() == null) {
            staff.setParkinglogList(new ArrayList<Parkinglog>());
        }
        if (staff.getRefundexceptionList() == null) {
            staff.setRefundexceptionList(new ArrayList<Refundexception>());
        }
        if (staff.getRefundexceptionList1() == null) {
            staff.setRefundexceptionList1(new ArrayList<Refundexception>());
        }
        if (staff.getAuditlogList() == null) {
            staff.setAuditlogList(new ArrayList<Auditlog>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            // Attach relationships for managed persistence context synchronization
            List<Ticket> attachedTicketList = new ArrayList<Ticket>();
            for (Ticket ticketListTicketToAttach : staff.getTicketList()) {
                ticketListTicketToAttach = em.getReference(ticketListTicketToAttach.getClass(), ticketListTicketToAttach.getTicketId());
                attachedTicketList.add(ticketListTicketToAttach);
            }
            staff.setTicketList(attachedTicketList);
            List<Ticket> attachedTicketList1 = new ArrayList<Ticket>();
            for (Ticket ticketList1TicketToAttach : staff.getTicketList1()) {
                ticketList1TicketToAttach = em.getReference(ticketList1TicketToAttach.getClass(), ticketList1TicketToAttach.getTicketId());
                attachedTicketList1.add(ticketList1TicketToAttach);
            }
            staff.setTicketList1(attachedTicketList1);
            List<Parkinglog> attachedParkinglogList = new ArrayList<Parkinglog>();
            for (Parkinglog parkinglogListParkinglogToAttach : staff.getParkinglogList()) {
                parkinglogListParkinglogToAttach = em.getReference(parkinglogListParkinglogToAttach.getClass(), parkinglogListParkinglogToAttach.getLogId());
                attachedParkinglogList.add(parkinglogListParkinglogToAttach);
            }
            staff.setParkinglogList(attachedParkinglogList);
            List<Refundexception> attachedRefundexceptionList = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionListRefundexceptionToAttach : staff.getRefundexceptionList()) {
                refundexceptionListRefundexceptionToAttach = em.getReference(refundexceptionListRefundexceptionToAttach.getClass(), refundexceptionListRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionList.add(refundexceptionListRefundexceptionToAttach);
            }
            staff.setRefundexceptionList(attachedRefundexceptionList);
            List<Refundexception> attachedRefundexceptionList1 = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionList1RefundexceptionToAttach : staff.getRefundexceptionList1()) {
                refundexceptionList1RefundexceptionToAttach = em.getReference(refundexceptionList1RefundexceptionToAttach.getClass(), refundexceptionList1RefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionList1.add(refundexceptionList1RefundexceptionToAttach);
            }
            staff.setRefundexceptionList1(attachedRefundexceptionList1);
            List<Auditlog> attachedAuditlogList = new ArrayList<Auditlog>();
            for (Auditlog auditlogListAuditlogToAttach : staff.getAuditlogList()) {
                auditlogListAuditlogToAttach = em.getReference(auditlogListAuditlogToAttach.getClass(), auditlogListAuditlogToAttach.getAuditId());
                attachedAuditlogList.add(auditlogListAuditlogToAttach);
            }
            staff.setAuditlogList(attachedAuditlogList);
            em.persist(staff);
            // Reconcile reverse relationships by merging each entity
            for (Ticket ticketListTicket : staff.getTicketList()) {
                Staff oldCheckInByOfTicketListTicket = ticketListTicket.getCheckInBy();
                ticketListTicket.setCheckInBy(staff);
                ticketListTicket = em.merge(ticketListTicket);
                if (oldCheckInByOfTicketListTicket != null) {
                    oldCheckInByOfTicketListTicket.getTicketList().remove(ticketListTicket);
                    oldCheckInByOfTicketListTicket = em.merge(oldCheckInByOfTicketListTicket);
                }
            }
            for (Ticket ticketList1Ticket : staff.getTicketList1()) {
                Staff oldCheckOutByOfTicketList1Ticket = ticketList1Ticket.getCheckOutBy();
                ticketList1Ticket.setCheckOutBy(staff);
                ticketList1Ticket = em.merge(ticketList1Ticket);
                if (oldCheckOutByOfTicketList1Ticket != null) {
                    oldCheckOutByOfTicketList1Ticket.getTicketList1().remove(ticketList1Ticket);
                    oldCheckOutByOfTicketList1Ticket = em.merge(oldCheckOutByOfTicketList1Ticket);
                }
            }
            for (Parkinglog parkinglogListParkinglog : staff.getParkinglogList()) {
                Staff oldStaffIdOfParkinglogListParkinglog = parkinglogListParkinglog.getStaffId();
                parkinglogListParkinglog.setStaffId(staff);
                parkinglogListParkinglog = em.merge(parkinglogListParkinglog);
                if (oldStaffIdOfParkinglogListParkinglog != null) {
                    oldStaffIdOfParkinglogListParkinglog.getParkinglogList().remove(parkinglogListParkinglog);
                    oldStaffIdOfParkinglogListParkinglog = em.merge(oldStaffIdOfParkinglogListParkinglog);
                }
            }
            for (Refundexception refundexceptionListRefundexception : staff.getRefundexceptionList()) {
                Staff oldCreatedByOfRefundexceptionListRefundexception = refundexceptionListRefundexception.getCreatedBy();
                refundexceptionListRefundexception.setCreatedBy(staff);
                refundexceptionListRefundexception = em.merge(refundexceptionListRefundexception);
                if (oldCreatedByOfRefundexceptionListRefundexception != null) {
                    oldCreatedByOfRefundexceptionListRefundexception.getRefundexceptionList().remove(refundexceptionListRefundexception);
                    oldCreatedByOfRefundexceptionListRefundexception = em.merge(oldCreatedByOfRefundexceptionListRefundexception);
                }
            }
            for (Refundexception refundexceptionList1Refundexception : staff.getRefundexceptionList1()) {
                Staff oldHandledByOfRefundexceptionList1Refundexception = refundexceptionList1Refundexception.getHandledBy();
                refundexceptionList1Refundexception.setHandledBy(staff);
                refundexceptionList1Refundexception = em.merge(refundexceptionList1Refundexception);
                if (oldHandledByOfRefundexceptionList1Refundexception != null) {
                    oldHandledByOfRefundexceptionList1Refundexception.getRefundexceptionList1().remove(refundexceptionList1Refundexception);
                    oldHandledByOfRefundexceptionList1Refundexception = em.merge(oldHandledByOfRefundexceptionList1Refundexception);
                }
            }
            for (Auditlog auditlogListAuditlog : staff.getAuditlogList()) {
                Staff oldStaffIdOfAuditlogListAuditlog = auditlogListAuditlog.getStaffId();
                auditlogListAuditlog.setStaffId(staff);
                auditlogListAuditlog = em.merge(auditlogListAuditlog);
                if (oldStaffIdOfAuditlogListAuditlog != null) {
                    oldStaffIdOfAuditlogListAuditlog.getAuditlogList().remove(auditlogListAuditlog);
                    oldStaffIdOfAuditlogListAuditlog = em.merge(oldStaffIdOfAuditlogListAuditlog);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findStaff(staff.getStaffId()) != null) {
                throw new PreexistingEntityException("Staff " + staff + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /**
     * Applies updates to an existing Staff entity.
     * Prevents orphan violations if associations mandate non-nullable structures.
     *
     * @param staff the detached entity containing the modified fields
     * @throws IllegalOrphanException if the update drops required relational references
     * @throws NonexistentEntityException if the Staff entity lacks a corresponding database record
     * @throws Exception if an unexpected error stops the edit transaction
     */
    public void edit(Staff staff) throws IllegalOrphanException, NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            // Obtain persistent instance to verify historical relationships
            Staff persistentStaff = em.find(Staff.class, staff.getStaffId());
            List<Ticket> ticketListOld = persistentStaff.getTicketList();
            List<Ticket> ticketListNew = staff.getTicketList();
            List<Ticket> ticketList1Old = persistentStaff.getTicketList1();
            List<Ticket> ticketList1New = staff.getTicketList1();
            List<Parkinglog> parkinglogListOld = persistentStaff.getParkinglogList();
            List<Parkinglog> parkinglogListNew = staff.getParkinglogList();
            List<Refundexception> refundexceptionListOld = persistentStaff.getRefundexceptionList();
            List<Refundexception> refundexceptionListNew = staff.getRefundexceptionList();
            List<Refundexception> refundexceptionList1Old = persistentStaff.getRefundexceptionList1();
            List<Refundexception> refundexceptionList1New = staff.getRefundexceptionList1();
            List<Auditlog> auditlogListOld = persistentStaff.getAuditlogList();
            List<Auditlog> auditlogListNew = staff.getAuditlogList();
            
            // Validate illegal orphan constraints (e.g., parking logs require a valid staffId)
            List<String> illegalOrphanMessages = null;
            for (Parkinglog parkinglogListOldParkinglog : parkinglogListOld) {
                if (!parkinglogListNew.contains(parkinglogListOldParkinglog)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Parkinglog " + parkinglogListOldParkinglog + " since its staffId field is not nullable.");
                }
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            List<Ticket> attachedTicketListNew = new ArrayList<Ticket>();
            for (Ticket ticketListNewTicketToAttach : ticketListNew) {
                ticketListNewTicketToAttach = em.getReference(ticketListNewTicketToAttach.getClass(), ticketListNewTicketToAttach.getTicketId());
                attachedTicketListNew.add(ticketListNewTicketToAttach);
            }
            ticketListNew = attachedTicketListNew;
            staff.setTicketList(ticketListNew);
            List<Ticket> attachedTicketList1New = new ArrayList<Ticket>();
            for (Ticket ticketList1NewTicketToAttach : ticketList1New) {
                ticketList1NewTicketToAttach = em.getReference(ticketList1NewTicketToAttach.getClass(), ticketList1NewTicketToAttach.getTicketId());
                attachedTicketList1New.add(ticketList1NewTicketToAttach);
            }
            ticketList1New = attachedTicketList1New;
            staff.setTicketList1(ticketList1New);
            List<Parkinglog> attachedParkinglogListNew = new ArrayList<Parkinglog>();
            for (Parkinglog parkinglogListNewParkinglogToAttach : parkinglogListNew) {
                parkinglogListNewParkinglogToAttach = em.getReference(parkinglogListNewParkinglogToAttach.getClass(), parkinglogListNewParkinglogToAttach.getLogId());
                attachedParkinglogListNew.add(parkinglogListNewParkinglogToAttach);
            }
            parkinglogListNew = attachedParkinglogListNew;
            staff.setParkinglogList(parkinglogListNew);
            List<Refundexception> attachedRefundexceptionListNew = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionListNewRefundexceptionToAttach : refundexceptionListNew) {
                refundexceptionListNewRefundexceptionToAttach = em.getReference(refundexceptionListNewRefundexceptionToAttach.getClass(), refundexceptionListNewRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionListNew.add(refundexceptionListNewRefundexceptionToAttach);
            }
            refundexceptionListNew = attachedRefundexceptionListNew;
            staff.setRefundexceptionList(refundexceptionListNew);
            List<Refundexception> attachedRefundexceptionList1New = new ArrayList<Refundexception>();
            for (Refundexception refundexceptionList1NewRefundexceptionToAttach : refundexceptionList1New) {
                refundexceptionList1NewRefundexceptionToAttach = em.getReference(refundexceptionList1NewRefundexceptionToAttach.getClass(), refundexceptionList1NewRefundexceptionToAttach.getRefundExceptionId());
                attachedRefundexceptionList1New.add(refundexceptionList1NewRefundexceptionToAttach);
            }
            refundexceptionList1New = attachedRefundexceptionList1New;
            staff.setRefundexceptionList1(refundexceptionList1New);
            List<Auditlog> attachedAuditlogListNew = new ArrayList<Auditlog>();
            for (Auditlog auditlogListNewAuditlogToAttach : auditlogListNew) {
                auditlogListNewAuditlogToAttach = em.getReference(auditlogListNewAuditlogToAttach.getClass(), auditlogListNewAuditlogToAttach.getAuditId());
                attachedAuditlogListNew.add(auditlogListNewAuditlogToAttach);
            }
            auditlogListNew = attachedAuditlogListNew;
            staff.setAuditlogList(auditlogListNew);
            
            // Re-merge with database
            staff = em.merge(staff);
            for (Ticket ticketListOldTicket : ticketListOld) {
                if (!ticketListNew.contains(ticketListOldTicket)) {
                    ticketListOldTicket.setCheckInBy(null);
                    ticketListOldTicket = em.merge(ticketListOldTicket);
                }
            }
            for (Ticket ticketListNewTicket : ticketListNew) {
                if (!ticketListOld.contains(ticketListNewTicket)) {
                    Staff oldCheckInByOfTicketListNewTicket = ticketListNewTicket.getCheckInBy();
                    ticketListNewTicket.setCheckInBy(staff);
                    ticketListNewTicket = em.merge(ticketListNewTicket);
                    if (oldCheckInByOfTicketListNewTicket != null && !oldCheckInByOfTicketListNewTicket.equals(staff)) {
                        oldCheckInByOfTicketListNewTicket.getTicketList().remove(ticketListNewTicket);
                        oldCheckInByOfTicketListNewTicket = em.merge(oldCheckInByOfTicketListNewTicket);
                    }
                }
            }
            for (Ticket ticketList1OldTicket : ticketList1Old) {
                if (!ticketList1New.contains(ticketList1OldTicket)) {
                    ticketList1OldTicket.setCheckOutBy(null);
                    ticketList1OldTicket = em.merge(ticketList1OldTicket);
                }
            }
            for (Ticket ticketList1NewTicket : ticketList1New) {
                if (!ticketList1Old.contains(ticketList1NewTicket)) {
                    Staff oldCheckOutByOfTicketList1NewTicket = ticketList1NewTicket.getCheckOutBy();
                    ticketList1NewTicket.setCheckOutBy(staff);
                    ticketList1NewTicket = em.merge(ticketList1NewTicket);
                    if (oldCheckOutByOfTicketList1NewTicket != null && !oldCheckOutByOfTicketList1NewTicket.equals(staff)) {
                        oldCheckOutByOfTicketList1NewTicket.getTicketList1().remove(ticketList1NewTicket);
                        oldCheckOutByOfTicketList1NewTicket = em.merge(oldCheckOutByOfTicketList1NewTicket);
                    }
                }
            }
            for (Parkinglog parkinglogListNewParkinglog : parkinglogListNew) {
                if (!parkinglogListOld.contains(parkinglogListNewParkinglog)) {
                    Staff oldStaffIdOfParkinglogListNewParkinglog = parkinglogListNewParkinglog.getStaffId();
                    parkinglogListNewParkinglog.setStaffId(staff);
                    parkinglogListNewParkinglog = em.merge(parkinglogListNewParkinglog);
                    if (oldStaffIdOfParkinglogListNewParkinglog != null && !oldStaffIdOfParkinglogListNewParkinglog.equals(staff)) {
                        oldStaffIdOfParkinglogListNewParkinglog.getParkinglogList().remove(parkinglogListNewParkinglog);
                        oldStaffIdOfParkinglogListNewParkinglog = em.merge(oldStaffIdOfParkinglogListNewParkinglog);
                    }
                }
            }
            for (Refundexception refundexceptionListOldRefundexception : refundexceptionListOld) {
                if (!refundexceptionListNew.contains(refundexceptionListOldRefundexception)) {
                    refundexceptionListOldRefundexception.setCreatedBy(null);
                    refundexceptionListOldRefundexception = em.merge(refundexceptionListOldRefundexception);
                }
            }
            for (Refundexception refundexceptionListNewRefundexception : refundexceptionListNew) {
                if (!refundexceptionListOld.contains(refundexceptionListNewRefundexception)) {
                    Staff oldCreatedByOfRefundexceptionListNewRefundexception = refundexceptionListNewRefundexception.getCreatedBy();
                    refundexceptionListNewRefundexception.setCreatedBy(staff);
                    refundexceptionListNewRefundexception = em.merge(refundexceptionListNewRefundexception);
                    if (oldCreatedByOfRefundexceptionListNewRefundexception != null && !oldCreatedByOfRefundexceptionListNewRefundexception.equals(staff)) {
                        oldCreatedByOfRefundexceptionListNewRefundexception.getRefundexceptionList().remove(refundexceptionListNewRefundexception);
                        oldCreatedByOfRefundexceptionListNewRefundexception = em.merge(oldCreatedByOfRefundexceptionListNewRefundexception);
                    }
                }
            }
            for (Refundexception refundexceptionList1OldRefundexception : refundexceptionList1Old) {
                if (!refundexceptionList1New.contains(refundexceptionList1OldRefundexception)) {
                    refundexceptionList1OldRefundexception.setHandledBy(null);
                    refundexceptionList1OldRefundexception = em.merge(refundexceptionList1OldRefundexception);
                }
            }
            for (Refundexception refundexceptionList1NewRefundexception : refundexceptionList1New) {
                if (!refundexceptionList1Old.contains(refundexceptionList1NewRefundexception)) {
                    Staff oldHandledByOfRefundexceptionList1NewRefundexception = refundexceptionList1NewRefundexception.getHandledBy();
                    refundexceptionList1NewRefundexception.setHandledBy(staff);
                    refundexceptionList1NewRefundexception = em.merge(refundexceptionList1NewRefundexception);
                    if (oldHandledByOfRefundexceptionList1NewRefundexception != null && !oldHandledByOfRefundexceptionList1NewRefundexception.equals(staff)) {
                        oldHandledByOfRefundexceptionList1NewRefundexception.getRefundexceptionList1().remove(refundexceptionList1NewRefundexception);
                        oldHandledByOfRefundexceptionList1NewRefundexception = em.merge(oldHandledByOfRefundexceptionList1NewRefundexception);
                    }
                }
            }
            for (Auditlog auditlogListOldAuditlog : auditlogListOld) {
                if (!auditlogListNew.contains(auditlogListOldAuditlog)) {
                    auditlogListOldAuditlog.setStaffId(null);
                    auditlogListOldAuditlog = em.merge(auditlogListOldAuditlog);
                }
            }
            for (Auditlog auditlogListNewAuditlog : auditlogListNew) {
                if (!auditlogListOld.contains(auditlogListNewAuditlog)) {
                    Staff oldStaffIdOfAuditlogListNewAuditlog = auditlogListNewAuditlog.getStaffId();
                    auditlogListNewAuditlog.setStaffId(staff);
                    auditlogListNewAuditlog = em.merge(auditlogListNewAuditlog);
                    if (oldStaffIdOfAuditlogListNewAuditlog != null && !oldStaffIdOfAuditlogListNewAuditlog.equals(staff)) {
                        oldStaffIdOfAuditlogListNewAuditlog.getAuditlogList().remove(auditlogListNewAuditlog);
                        oldStaffIdOfAuditlogListNewAuditlog = em.merge(oldStaffIdOfAuditlogListNewAuditlog);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = staff.getStaffId();
                if (findStaff(id) == null) {
                    throw new NonexistentEntityException("The staff with id " + id + " no longer exists.");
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
     * Removes a Staff member from the database, checking for constraints before deletion.
     *
     * @param id the primary key of the Staff to destroy
     * @throws IllegalOrphanException if deletion creates null foreign key problems in dependencies
     * @throws NonexistentEntityException if the Staff entity is not found
     */
    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Staff staff;
            try {
                staff = em.getReference(Staff.class, id);
                staff.getStaffId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The staff with id " + id + " no longer exists.", enfe);
            }
            // Enforce relational referential integrity mapping before completing destruction
            List<String> illegalOrphanMessages = null;
            List<Parkinglog> parkinglogListOrphanCheck = staff.getParkinglogList();
            for (Parkinglog parkinglogListOrphanCheckParkinglog : parkinglogListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Staff (" + staff + ") cannot be destroyed since the Parkinglog " + parkinglogListOrphanCheckParkinglog + " in its parkinglogList field has a non-nullable staffId field.");
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            List<Ticket> ticketList = staff.getTicketList();
            for (Ticket ticketListTicket : ticketList) {
                ticketListTicket.setCheckInBy(null);
                ticketListTicket = em.merge(ticketListTicket);
            }
            List<Ticket> ticketList1 = staff.getTicketList1();
            for (Ticket ticketList1Ticket : ticketList1) {
                ticketList1Ticket.setCheckOutBy(null);
                ticketList1Ticket = em.merge(ticketList1Ticket);
            }
            List<Refundexception> refundexceptionList = staff.getRefundexceptionList();
            for (Refundexception refundexceptionListRefundexception : refundexceptionList) {
                refundexceptionListRefundexception.setCreatedBy(null);
                refundexceptionListRefundexception = em.merge(refundexceptionListRefundexception);
            }
            List<Refundexception> refundexceptionList1 = staff.getRefundexceptionList1();
            for (Refundexception refundexceptionList1Refundexception : refundexceptionList1) {
                refundexceptionList1Refundexception.setHandledBy(null);
                refundexceptionList1Refundexception = em.merge(refundexceptionList1Refundexception);
            }
            List<Auditlog> auditlogList = staff.getAuditlogList();
            for (Auditlog auditlogListAuditlog : auditlogList) {
                auditlogListAuditlog.setStaffId(null);
                auditlogListAuditlog = em.merge(auditlogListAuditlog);
            }
            em.remove(staff);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    /* ── Data Lookup Operations ───────────────────────── */

    /**
     * Fetches all registered Staff entities from the database.
     *
     * @return a List containing every Staff record
     */
    public List<Staff> findStaffEntities() {
        return findStaffEntities(true, -1, -1);
    }

    /**
     * Fetches a paginated sub-list of Staff entities.
     *
     * @param maxResults the maximum size of the returned subset
     * @param firstResult the starting position mapping to the underlying result set
     * @return the paginated Staff records
     */
    public List<Staff> findStaffEntities(int maxResults, int firstResult) {
        return findStaffEntities(false, maxResults, firstResult);
    }

    /**
     * Executes the JPA CriteriaQuery to find Staff members based on limit offsets.
     *
     * @param all applies limit offsets if false
     * @param maxResults upper limit for pagination
     * @param firstResult index origin for pagination
     * @return the resulting List of Staff objects
     */
    private List<Staff> findStaffEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Staff.class));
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
     * Locates a particular Staff entity via primary key.
     *
     * @param id the unique staff identifier
     * @return the Staff matching the id, or null if omitted
     */
    public Staff findStaff(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Staff.class, id);
        } finally {
            em.close();
        }
    }

    /**
     * Extracts the aggregated count of Staff members.
     *
     * @return the total number of staff rows
     */
    public int getStaffCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Staff> rt = cq.from(Staff.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    /* ── Specialized Access & Authentication Operations ───────────────────────── */

    /**
     * Finds an active staff account by email for the password-reset workflow.
     * Evaluates a named or native JPQL query configured in {@link SQLCommands#ACTIVE_STAFF_BY_EMAIL}.
     *
     * @param email the email address to find
     * @return the active staff account, or null when not found
     */
    public Staff findActiveStaffByEmail(String email) {
        EntityManager em = getEntityManager();
        try {
            List<Staff> results = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_EMAIL, Staff.class)
                    .setParameter("email", email)
                    .getResultList();
            return results.isEmpty() ? null : results.get(0);
        } finally {
            em.close();
        }
    }

    /**
     * Finds an active staff account by name and email for the password-reset workflow.
     * Evaluates {@link SQLCommands#ACTIVE_STAFF_BY_NAME_AND_EMAIL}.
     * Incorporates fuzzy fallback matching by stripping spaces for name comparison.
     *
     * @param name  the staff display name to find
     * @param email the email address to find
     * @return the active staff account, or null when not found
     */
    public Staff findActiveStaffByNameAndEmail(String name, String email) {
        if (name == null || email == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            // Match name and email exactly using database query parameters
            List<Staff> results = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_NAME_AND_EMAIL, Staff.class)
                    .setParameter("name", name.trim())
                    .setParameter("email", email.trim())
                    .getResultList();
            if (!results.isEmpty()) {
                return results.get(0);
            }

            // Fallback: match email strictly, and then match name ignoring spaces and case in memory
            List<Staff> allStaff = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_EMAIL, Staff.class)
                    .setParameter("email", email.trim())
                    .getResultList();
            String nameNoSpaces = name.trim().replace(" ", "").toLowerCase();
            for (Staff s : allStaff) {
                if (s.getName() != null && s.getName().replace(" ", "").equalsIgnoreCase(nameNoSpaces)) {
                    return s;
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /* ── Staff Management & Account Editing Operations ───────────────────────── */

    /**
     * Returns every staff member ordered by staff identifier.
     * Evaluates {@link SQLCommands#STAFF_LIST_ALL}.
     *
     * @return a list of all {@link Staff} entities
     */
    public List<Staff> getAllStaff() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(SQLCommands.STAFF_LIST_ALL, Staff.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Active staff and attendants available for shift assignment dropdowns.
     *
     * @return assignable staff ordered by name
     */
    public List<Staff> listAssignableStaff() {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT s FROM Staff s "
                    + "WHERE LOWER(s.status) = 'active' "
                    + "AND LOWER(s.role) IN ('staff', 'attendant') "
                    + "ORDER BY s.name",
                    Staff.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Checks whether a staff member with the given name or email already exists.
     * Evaluates {@link SQLCommands#STAFF_COUNT_BY_NAME_OR_EMAIL}.
     * Helps enforce uniqueness before creating a new account.
     *
     * @param name  the staff name to check
     * @param email the staff email to check
     * @return true if a matching staff record exists
     */
    public boolean staffExistsByNameOrEmail(String name, String email) {
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery(SQLCommands.STAFF_COUNT_BY_NAME_OR_EMAIL, Long.class)
                    .setParameter("name", name)
                    .setParameter("email", email)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    /**
     * Checks whether a different staff member with the given name or email
     * already exists. Evaluates {@link SQLCommands#STAFF_COUNT_BY_NAME_OR_EMAIL_EXCLUDING}.
     * Useful for preventing duplication during account edits.
     *
     * @param name      the staff name to check
     * @param email     the staff email to check
     * @param excludeId the staff identifier to exclude from the check
     * @return true if a matching staff record (other than the excluded one) exists
     */
    public boolean staffExistsByNameOrEmailExcluding(String name, String email, Integer excludeId) {
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery(
                    SQLCommands.STAFF_COUNT_BY_NAME_OR_EMAIL_EXCLUDING, Long.class)
                    .setParameter("name", name)
                    .setParameter("email", email)
                    .setParameter("excludeId", excludeId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    public boolean staffExistsByPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) return false;
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery("SELECT COUNT(s) FROM Staff s WHERE s.phone = :phone", Long.class)
                    .setParameter("phone", phone.trim())
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    public boolean staffExistsByPhoneExcluding(String phone, Integer excludeId) {
        if (phone == null || phone.trim().isEmpty()) return false;
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery("SELECT COUNT(s) FROM Staff s WHERE s.phone = :phone AND s.staffId <> :excludeId", Long.class)
                    .setParameter("phone", phone.trim())
                    .setParameter("excludeId", excludeId)
                    .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    /**
     * Adds a new staff member with the given details and hashed password.
     * Inserts directly into the database within an active transaction.
     *
     * @param name           the staff display name
     * @param phone          the staff phone number
     * @param email          the staff email address
     * @param role           the assigned role (admin, manager, staff, attendant)
     * @param hashedPassword the PBKDF2-hashed password
     */
    public void addStaff(String name, String phone, String email, String role, String hashedPassword) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            // Instantiate and map the new entity parameters
            Staff staff = new Staff();
            staff.setName(name);
            staff.setPhone(phone);
            staff.setEmail(email);
            staff.setRole(role);
            staff.setPassword(hashedPassword);
            staff.setStatus("active");
            staff.setCreateAt(new java.util.Date());
            em.persist(staff);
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
     * Updates a staff member's profile fields (name, phone, email).
     * Secures database writes inside a localized transaction block.
     *
     * @param staffId the staff identifier
     * @param name    the new display name
     * @param phone   the new phone number
     * @param email   the new email address
     * @return the number of rows updated (0 if not found, 1 on success)
     */
    public int updateStaffProfile(Integer staffId, String name, String phone, String email) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setName(name);
            staff.setPhone(phone);
            staff.setEmail(email);
            em.getTransaction().commit();
            return 1;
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
     * Sets a staff member's account status (e.g. "active" or "inactive").
     *
     * @param staffId the staff identifier
     * @param status  the new status value
     * @return the number of rows updated (0 if not found, 1 on success)
     */
    public int setStaffStatus(Integer staffId, String status) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setStatus(status);
            em.getTransaction().commit();
            return 1;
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
     * Sets a staff member's role.
     *
     * @param staffId the staff identifier
     * @param role    the new role value
     * @return the number of rows updated (0 if not found, 1 on success)
     */
    public int setStaffRole(Integer staffId, String role) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return 0;
            }
            staff.setRole(role);
            em.getTransaction().commit();
            return 1;
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }

    /* ── Login & Credential Operations ───────────────────────── */

    /**
     * Verifies credentials against active staff accounts.
     * Evaluates {@link SQLCommands#STAFF_LOGIN_CANDIDATES}.
     * Checks password hash matching via utilities and confirms active status.
     * Accepts phone number, email, or name as the login identifier.
     *
     * @param inputName          the phone number, email, or name entered by the user
     * @param inputPlainPassword the plain text password
     * @return the authenticated {@link Staff} entity if valid and active, or null
     */
    public Staff verifyCredentials(String inputName, String inputPlainPassword) {
        if (inputName == null || inputPlainPassword == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            String cleanInput = inputName.trim();
            // Search exact string matches based on input parameters (phone, email, or name)
            List<Staff> candidates = em.createQuery(SQLCommands.STAFF_LOGIN_CANDIDATES, Staff.class)
                    .setParameter("input", cleanInput)
                    .getResultList();
            
            // Fallback for names containing spaces processed as contiguous blocks
            // (only relevant when input is a name, not phone/email)
            if (candidates.isEmpty()) {
                // Try matching phone number with common formatting variations
                String phoneDigits = cleanInput.replaceAll("[^0-9+]", "");
                if (!phoneDigits.isEmpty() && !phoneDigits.equals(cleanInput)) {
                    candidates = em.createQuery(
                        "SELECT s FROM Staff s WHERE s.phone = :phone", Staff.class)
                        .setParameter("phone", phoneDigits)
                        .getResultList();
                }
                // If still no match, try name fallback
                if (candidates.isEmpty()) {
                    List<Staff> allStaff = em.createQuery(SQLCommands.STAFF_LIST_ALL, Staff.class).getResultList();
                    String inputNoSpaces = cleanInput.replace(" ", "").toLowerCase();
                    for (Staff s : allStaff) {
                        if (s.getName() != null && s.getName().replace(" ", "").equalsIgnoreCase(inputNoSpaces)) {
                            candidates.add(s);
                        }
                    }
                }
            }
            
            // Validate password for matching candidates
            for (Staff staff : candidates) {
                String stored = staff.getPassword();
                if (stored != null && utils.PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    // Check if account is temporarily locked
                    if (staff.getLockedUntil() != null && staff.getLockedUntil().after(new Date())) {
                        return null; // Account locked — do not authenticate
                    }
                    if ("active".equalsIgnoreCase(staff.getStatus())) {
                        return staff;
                    }
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /**
     * Returns the account status string only when the supplied password is correct.
     * Evaluates {@link SQLCommands#STAFF_LOGIN_CANDIDATES} to check status separately.
     * Allows system to identify locked or inactive accounts explicitly upon successful credential match.
     * Accepts phone number, email, or name as the login identifier.
     *
     * @param inputName          the phone number, email, or name entered by the user
     * @param inputPlainPassword the plain text password
     * @return the status string if password matches, or null
     */
    public String getStatusForValidCredentials(String inputName, String inputPlainPassword) {
        if (inputName == null || inputPlainPassword == null) {
            return null;
        }
        EntityManager em = getEntityManager();
        try {
            String cleanInput = inputName.trim();
            List<Staff> candidates = em.createQuery(SQLCommands.STAFF_LOGIN_CANDIDATES, Staff.class)
                    .setParameter("input", cleanInput)
                    .getResultList();
            if (candidates.isEmpty()) {
                // Try matching phone number with common formatting variations
                String phoneDigits = cleanInput.replaceAll("[^0-9+]", "");
                if (!phoneDigits.isEmpty() && !phoneDigits.equals(cleanInput)) {
                    candidates = em.createQuery(
                        "SELECT s FROM Staff s WHERE s.phone = :phone", Staff.class)
                        .setParameter("phone", phoneDigits)
                        .getResultList();
                }
                // If still no match, try name fallback
                if (candidates.isEmpty()) {
                    List<Staff> allStaff = em.createQuery(SQLCommands.STAFF_LIST_ALL, Staff.class).getResultList();
                    String inputNoSpaces = cleanInput.replace(" ", "").toLowerCase();
                    for (Staff s : allStaff) {
                        if (s.getName() != null && s.getName().replace(" ", "").equalsIgnoreCase(inputNoSpaces)) {
                            candidates.add(s);
                        }
                    }
                }
            }
            for (Staff staff : candidates) {
                String stored = staff.getPassword();
                if (stored != null && utils.PasswordUtils.verify(inputPlainPassword, stored.trim())) {
                    // Check temporary lockout first — takes priority over regular status
                    if (staff.getLockedUntil() != null && staff.getLockedUntil().after(new Date())) {
                        return "locked";
                    }
                    return staff.getStatus() == null ? "" : staff.getStatus().trim();
                }
            }
            return null;
        } finally {
            em.close();
        }
    }

    /**
     * Records a failed login attempt against the staff account identified by
     * the supplied login identifier (name, email, or phone).
     *
     * <p>Only acts when exactly one candidate matches the identifier.
     * If the threshold (LOGIN_MAX_FAILED_ATTEMPTS) is reached, sets
     * {@code locked_until} to now + LOGIN_LOCKOUT_MINUTES.</p>
     *
     * @param identifier the login name, email, or phone used in the attempt
     */
    public void recordFailedLoginAttempt(String identifier) {
        if (identifier == null) return;
        EntityManager em = getEntityManager();
        try {
            String cleanInput = identifier.trim();
            List<Staff> candidates = em.createQuery(SQLCommands.STAFF_LOGIN_CANDIDATES, Staff.class)
                    .setParameter("input", cleanInput)
                    .getResultList();
            // Only increment when a single account is uniquely identified
            if (candidates.size() != 1) return;

            Staff staff = candidates.get(0);
            int attempts = (staff.getFailedAttempts() == null ? 0 : staff.getFailedAttempts()) + 1;
            int maxAttempts = getMaxFailedAttempts();

            em.getTransaction().begin();
            staff = em.merge(staff);
            staff.setFailedAttempts(attempts);
            if (attempts >= maxAttempts) {
                long lockoutMs = getLockoutDurationMillis();
                staff.setLockedUntil(new Date(System.currentTimeMillis() + lockoutMs));
            }
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            // Silently swallow — do not let lockout tracking break the login flow
        } finally {
            em.close();
        }
    }

    /**
     * Resets the failed-attempt counter and clears the lockout timer for a
     * staff member who has successfully authenticated.
     *
     * @param staff the authenticated staff entity
     */
    public void resetFailedAttempts(Staff staff) {
        if (staff == null || staff.getStaffId() == null) return;
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff persistent = em.find(Staff.class, staff.getStaffId());
            if (persistent != null) {
                persistent.setFailedAttempts(0);
                persistent.setLockedUntil(null);
            }
            em.getTransaction().commit();
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
        } finally {
            em.close();
        }
    }

    /**
     * Reads LOGIN_MAX_FAILED_ATTEMPTS from System_config, falling back to 5.
     */
    private int getMaxFailedAttempts() {
        try {
            String val = JpaFactory.getSystemConfigController().getValue("LOGIN_MAX_FAILED_ATTEMPTS");
            if (val != null) {
                return Math.max(1, Integer.parseInt(val.trim()));
            }
        } catch (Exception e) { /* fall through to default */ }
        return 5;
    }

    /**
     * Reads LOGIN_LOCKOUT_MINUTES from System_config, falling back to 10 minutes.
     */
    private long getLockoutDurationMillis() {
        try {
            String val = JpaFactory.getSystemConfigController().getValue("LOGIN_LOCKOUT_MINUTES");
            if (val != null) {
                return Math.max(1, Long.parseLong(val.trim())) * 60_000L;
            }
        } catch (Exception e) { /* fall through to default */ }
        return 10L * 60_000L;
    }

    /**
     * Updates the password for an active staff member found by email address.
     * Evaluates {@link SQLCommands#ACTIVE_STAFF_BY_EMAIL}.
     * Restricts manual resets on protected super admin accounts.
     *
     * @param email          the email address of the active staff account
     * @param hashedPassword the new hashed password
     * @return true if an active account was updated successfully
     */
    public boolean updatePasswordByEmail(String email, String hashedPassword) {
        if (email == null || hashedPassword == null) {
            return false;
        }
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            String searchEmail = email.trim();
            // Block password overrides on primary super admin contacts
            if ("quocbaophuong@gmail.com".equalsIgnoreCase(searchEmail) || "quocbaophulong@gmail.com".equalsIgnoreCase(searchEmail)) {
                em.getTransaction().rollback();
                return false;
            }
            
            // Execute the update
            List<Staff> activeStaff = em.createQuery(SQLCommands.ACTIVE_STAFF_BY_EMAIL, Staff.class)
                    .setParameter("email", searchEmail)
                    .getResultList();
            if (activeStaff.isEmpty()) {
                em.getTransaction().rollback();
                return false;
            }
            Staff staff = activeStaff.get(0);
            staff.setPassword(hashedPassword);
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

    /* ── Profile Modification & Specific Verification Operations ───────────────────────── */

    /**
     * Checks whether an email address is already in use by another staff member.
     * Prevents duplicate emails when a staff member updates their own profile.
     *
     * @param email     the email address to check
     * @param excludeId the ID of the staff member making the request
     * @return true if the email is used by another account
     */
    public boolean isEmailUsedByAnotherStaff(String email, Integer excludeId) {
        if (email == null || excludeId == null) return false;
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery(
                "SELECT COUNT(s) FROM Staff s WHERE s.email = :email AND s.staffId != :excludeId", Long.class)
                .setParameter("email", email.trim())
                .setParameter("excludeId", excludeId)
                .getSingleResult();
            return count != null && count > 0;
        } finally {
            em.close();
        }
    }

    /**
     * Updates the contact details (phone and email) for a specific staff member.
     *
     * @param staffId the identifier of the staff
     * @param phone   the new phone number
     * @param email   the new email address
     * @return true if the update committed successfully, false otherwise
     */
    public boolean updateOwnContact(Integer staffId, String phone, String email) {
        if (staffId == null) return false;
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return false;
            }
            if (phone != null) staff.setPhone(phone.trim());
            if (email != null) staff.setEmail(email.trim());
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            return false;
        } finally {
            em.close();
        }
    }

    /**
     * Verifies if a given plain-text password matches the stored hash for a specific staff ID.
     *
     * @param staffId       the staff identifier
     * @param plainPassword the plain-text password to verify
     * @return true if the password matches, false otherwise
     */
    public boolean verifyPasswordByStaffId(Integer staffId, String plainPassword) {
        if (staffId == null || plainPassword == null) return false;
        EntityManager em = getEntityManager();
        try {
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null || staff.getPassword() == null) return false;
            return utils.PasswordUtils.verify(plainPassword, staff.getPassword().trim());
        } finally {
            em.close();
        }
    }

    /**
     * Updates the password for a specific staff member by their staff ID.
     *
     * @param staffId           the staff identifier
     * @param newHashedPassword the new hashed password
     * @return true if the password was successfully updated, false otherwise
     */
    public boolean updatePasswordByStaffId(Integer staffId, String newHashedPassword) {
        if (staffId == null || newHashedPassword == null) return false;
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Staff staff = em.find(Staff.class, staffId);
            if (staff == null) {
                em.getTransaction().rollback();
                return false;
            }
            // Block password overrides on primary super admin contacts just in case
            if ("quocbaophuong@gmail.com".equalsIgnoreCase(staff.getEmail()) || "quocbaophulong@gmail.com".equalsIgnoreCase(staff.getEmail())) {
                em.getTransaction().rollback();
                return false;
            }
            staff.setPassword(newHashedPassword);
            em.getTransaction().commit();
            return true;
        } catch (Exception e) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            return false;
        } finally {
            em.close();
        }
    }
}
