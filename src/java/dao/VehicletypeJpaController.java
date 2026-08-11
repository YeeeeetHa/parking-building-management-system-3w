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
import dto.Booking;
import java.util.ArrayList;
import java.util.List;
import dto.Pricingrules;
import dto.Vehicle;
import dto.Vehicletype;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;

/**
 *
 * @author Walter Otter
 */
public class VehicletypeJpaController implements Serializable {

    public VehicletypeJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public void create(Vehicletype vehicletype) throws PreexistingEntityException, Exception {
        if (vehicletype.getBookingList() == null) {
            vehicletype.setBookingList(new ArrayList<Booking>());
        }
        if (vehicletype.getPricingrulesList() == null) {
            vehicletype.setPricingrulesList(new ArrayList<Pricingrules>());
        }
        if (vehicletype.getVehicleList() == null) {
            vehicletype.setVehicleList(new ArrayList<Vehicle>());
        }
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            List<Booking> attachedBookingList = new ArrayList<Booking>();
            for (Booking bookingListBookingToAttach : vehicletype.getBookingList()) {
                bookingListBookingToAttach = em.getReference(bookingListBookingToAttach.getClass(), bookingListBookingToAttach.getBookingId());
                attachedBookingList.add(bookingListBookingToAttach);
            }
            vehicletype.setBookingList(attachedBookingList);
            List<Pricingrules> attachedPricingrulesList = new ArrayList<Pricingrules>();
            for (Pricingrules pricingrulesListPricingrulesToAttach : vehicletype.getPricingrulesList()) {
                pricingrulesListPricingrulesToAttach = em.getReference(pricingrulesListPricingrulesToAttach.getClass(), pricingrulesListPricingrulesToAttach.getRuleId());
                attachedPricingrulesList.add(pricingrulesListPricingrulesToAttach);
            }
            vehicletype.setPricingrulesList(attachedPricingrulesList);
            List<Vehicle> attachedVehicleList = new ArrayList<Vehicle>();
            for (Vehicle vehicleListVehicleToAttach : vehicletype.getVehicleList()) {
                vehicleListVehicleToAttach = em.getReference(vehicleListVehicleToAttach.getClass(), vehicleListVehicleToAttach.getVehicleId());
                attachedVehicleList.add(vehicleListVehicleToAttach);
            }
            vehicletype.setVehicleList(attachedVehicleList);
            em.persist(vehicletype);
            for (Booking bookingListBooking : vehicletype.getBookingList()) {
                Vehicletype oldVehicleTypeIdOfBookingListBooking = bookingListBooking.getVehicleTypeId();
                bookingListBooking.setVehicleTypeId(vehicletype);
                bookingListBooking = em.merge(bookingListBooking);
                if (oldVehicleTypeIdOfBookingListBooking != null) {
                    oldVehicleTypeIdOfBookingListBooking.getBookingList().remove(bookingListBooking);
                    oldVehicleTypeIdOfBookingListBooking = em.merge(oldVehicleTypeIdOfBookingListBooking);
                }
            }
            for (Pricingrules pricingrulesListPricingrules : vehicletype.getPricingrulesList()) {
                Vehicletype oldVehicleTypeIdOfPricingrulesListPricingrules = pricingrulesListPricingrules.getVehicleTypeId();
                pricingrulesListPricingrules.setVehicleTypeId(vehicletype);
                pricingrulesListPricingrules = em.merge(pricingrulesListPricingrules);
                if (oldVehicleTypeIdOfPricingrulesListPricingrules != null) {
                    oldVehicleTypeIdOfPricingrulesListPricingrules.getPricingrulesList().remove(pricingrulesListPricingrules);
                    oldVehicleTypeIdOfPricingrulesListPricingrules = em.merge(oldVehicleTypeIdOfPricingrulesListPricingrules);
                }
            }
            for (Vehicle vehicleListVehicle : vehicletype.getVehicleList()) {
                Vehicletype oldVehicleTypeIdOfVehicleListVehicle = vehicleListVehicle.getVehicleTypeId();
                vehicleListVehicle.setVehicleTypeId(vehicletype);
                vehicleListVehicle = em.merge(vehicleListVehicle);
                if (oldVehicleTypeIdOfVehicleListVehicle != null) {
                    oldVehicleTypeIdOfVehicleListVehicle.getVehicleList().remove(vehicleListVehicle);
                    oldVehicleTypeIdOfVehicleListVehicle = em.merge(oldVehicleTypeIdOfVehicleListVehicle);
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findVehicletype(vehicletype.getVehicleTypeId()) != null) {
                throw new PreexistingEntityException("Vehicletype " + vehicletype + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void edit(Vehicletype vehicletype) throws IllegalOrphanException, NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Vehicletype persistentVehicletype = em.find(Vehicletype.class, vehicletype.getVehicleTypeId());
            List<Booking> bookingListOld = persistentVehicletype.getBookingList();
            List<Booking> bookingListNew = vehicletype.getBookingList();
            List<Pricingrules> pricingrulesListOld = persistentVehicletype.getPricingrulesList();
            List<Pricingrules> pricingrulesListNew = vehicletype.getPricingrulesList();
            List<Vehicle> vehicleListOld = persistentVehicletype.getVehicleList();
            List<Vehicle> vehicleListNew = vehicletype.getVehicleList();
            List<String> illegalOrphanMessages = null;
            for (Booking bookingListOldBooking : bookingListOld) {
                if (!bookingListNew.contains(bookingListOldBooking)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Booking " + bookingListOldBooking + " since its vehicleTypeId field is not nullable.");
                }
            }
            for (Pricingrules pricingrulesListOldPricingrules : pricingrulesListOld) {
                if (!pricingrulesListNew.contains(pricingrulesListOldPricingrules)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Pricingrules " + pricingrulesListOldPricingrules + " since its vehicleTypeId field is not nullable.");
                }
            }
            for (Vehicle vehicleListOldVehicle : vehicleListOld) {
                if (!vehicleListNew.contains(vehicleListOldVehicle)) {
                    if (illegalOrphanMessages == null) {
                        illegalOrphanMessages = new ArrayList<String>();
                    }
                    illegalOrphanMessages.add("You must retain Vehicle " + vehicleListOldVehicle + " since its vehicleTypeId field is not nullable.");
                }
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            List<Booking> attachedBookingListNew = new ArrayList<Booking>();
            for (Booking bookingListNewBookingToAttach : bookingListNew) {
                bookingListNewBookingToAttach = em.getReference(bookingListNewBookingToAttach.getClass(), bookingListNewBookingToAttach.getBookingId());
                attachedBookingListNew.add(bookingListNewBookingToAttach);
            }
            bookingListNew = attachedBookingListNew;
            vehicletype.setBookingList(bookingListNew);
            List<Pricingrules> attachedPricingrulesListNew = new ArrayList<Pricingrules>();
            for (Pricingrules pricingrulesListNewPricingrulesToAttach : pricingrulesListNew) {
                pricingrulesListNewPricingrulesToAttach = em.getReference(pricingrulesListNewPricingrulesToAttach.getClass(), pricingrulesListNewPricingrulesToAttach.getRuleId());
                attachedPricingrulesListNew.add(pricingrulesListNewPricingrulesToAttach);
            }
            pricingrulesListNew = attachedPricingrulesListNew;
            vehicletype.setPricingrulesList(pricingrulesListNew);
            List<Vehicle> attachedVehicleListNew = new ArrayList<Vehicle>();
            for (Vehicle vehicleListNewVehicleToAttach : vehicleListNew) {
                vehicleListNewVehicleToAttach = em.getReference(vehicleListNewVehicleToAttach.getClass(), vehicleListNewVehicleToAttach.getVehicleId());
                attachedVehicleListNew.add(vehicleListNewVehicleToAttach);
            }
            vehicleListNew = attachedVehicleListNew;
            vehicletype.setVehicleList(vehicleListNew);
            vehicletype = em.merge(vehicletype);
            for (Booking bookingListNewBooking : bookingListNew) {
                if (!bookingListOld.contains(bookingListNewBooking)) {
                    Vehicletype oldVehicleTypeIdOfBookingListNewBooking = bookingListNewBooking.getVehicleTypeId();
                    bookingListNewBooking.setVehicleTypeId(vehicletype);
                    bookingListNewBooking = em.merge(bookingListNewBooking);
                    if (oldVehicleTypeIdOfBookingListNewBooking != null && !oldVehicleTypeIdOfBookingListNewBooking.equals(vehicletype)) {
                        oldVehicleTypeIdOfBookingListNewBooking.getBookingList().remove(bookingListNewBooking);
                        oldVehicleTypeIdOfBookingListNewBooking = em.merge(oldVehicleTypeIdOfBookingListNewBooking);
                    }
                }
            }
            for (Pricingrules pricingrulesListNewPricingrules : pricingrulesListNew) {
                if (!pricingrulesListOld.contains(pricingrulesListNewPricingrules)) {
                    Vehicletype oldVehicleTypeIdOfPricingrulesListNewPricingrules = pricingrulesListNewPricingrules.getVehicleTypeId();
                    pricingrulesListNewPricingrules.setVehicleTypeId(vehicletype);
                    pricingrulesListNewPricingrules = em.merge(pricingrulesListNewPricingrules);
                    if (oldVehicleTypeIdOfPricingrulesListNewPricingrules != null && !oldVehicleTypeIdOfPricingrulesListNewPricingrules.equals(vehicletype)) {
                        oldVehicleTypeIdOfPricingrulesListNewPricingrules.getPricingrulesList().remove(pricingrulesListNewPricingrules);
                        oldVehicleTypeIdOfPricingrulesListNewPricingrules = em.merge(oldVehicleTypeIdOfPricingrulesListNewPricingrules);
                    }
                }
            }
            for (Vehicle vehicleListNewVehicle : vehicleListNew) {
                if (!vehicleListOld.contains(vehicleListNewVehicle)) {
                    Vehicletype oldVehicleTypeIdOfVehicleListNewVehicle = vehicleListNewVehicle.getVehicleTypeId();
                    vehicleListNewVehicle.setVehicleTypeId(vehicletype);
                    vehicleListNewVehicle = em.merge(vehicleListNewVehicle);
                    if (oldVehicleTypeIdOfVehicleListNewVehicle != null && !oldVehicleTypeIdOfVehicleListNewVehicle.equals(vehicletype)) {
                        oldVehicleTypeIdOfVehicleListNewVehicle.getVehicleList().remove(vehicleListNewVehicle);
                        oldVehicleTypeIdOfVehicleListNewVehicle = em.merge(oldVehicleTypeIdOfVehicleListNewVehicle);
                    }
                }
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = vehicletype.getVehicleTypeId();
                if (findVehicletype(id) == null) {
                    throw new NonexistentEntityException("The vehicletype with id " + id + " no longer exists.");
                }
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Vehicletype vehicletype;
            try {
                vehicletype = em.getReference(Vehicletype.class, id);
                vehicletype.getVehicleTypeId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The vehicletype with id " + id + " no longer exists.", enfe);
            }
            List<String> illegalOrphanMessages = null;
            List<Booking> bookingListOrphanCheck = vehicletype.getBookingList();
            for (Booking bookingListOrphanCheckBooking : bookingListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Vehicletype (" + vehicletype + ") cannot be destroyed since the Booking " + bookingListOrphanCheckBooking + " in its bookingList field has a non-nullable vehicleTypeId field.");
            }
            List<Pricingrules> pricingrulesListOrphanCheck = vehicletype.getPricingrulesList();
            for (Pricingrules pricingrulesListOrphanCheckPricingrules : pricingrulesListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Vehicletype (" + vehicletype + ") cannot be destroyed since the Pricingrules " + pricingrulesListOrphanCheckPricingrules + " in its pricingrulesList field has a non-nullable vehicleTypeId field.");
            }
            List<Vehicle> vehicleListOrphanCheck = vehicletype.getVehicleList();
            for (Vehicle vehicleListOrphanCheckVehicle : vehicleListOrphanCheck) {
                if (illegalOrphanMessages == null) {
                    illegalOrphanMessages = new ArrayList<String>();
                }
                illegalOrphanMessages.add("This Vehicletype (" + vehicletype + ") cannot be destroyed since the Vehicle " + vehicleListOrphanCheckVehicle + " in its vehicleList field has a non-nullable vehicleTypeId field.");
            }
            if (illegalOrphanMessages != null) {
                throw new IllegalOrphanException(illegalOrphanMessages);
            }
            em.remove(vehicletype);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<Vehicletype> findVehicletypeEntities() {
        return findVehicletypeEntities(true, -1, -1);
    }

    public List<Vehicletype> findVehicletypeEntities(int maxResults, int firstResult) {
        return findVehicletypeEntities(false, maxResults, firstResult);
    }

    private List<Vehicletype> findVehicletypeEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Vehicletype.class));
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

    public Vehicletype findVehicletype(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Vehicletype.class, id);
        } finally {
            em.close();
        }
    }

    public int getVehicletypeCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Vehicletype> rt = cq.from(Vehicletype.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }
    
}
