/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.PreexistingEntityException;
import java.io.Serializable;
import javax.persistence.Query;
import javax.persistence.criteria.CriteriaQuery;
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
                    em.merge(oldVehicleTypeIdOfBookingListBooking);
                }
            }
            for (Pricingrules pricingrulesListPricingrules : vehicletype.getPricingrulesList()) {
                Vehicletype oldVehicleTypeIdOfPricingrulesListPricingrules = pricingrulesListPricingrules.getVehicleTypeId();
                pricingrulesListPricingrules.setVehicleTypeId(vehicletype);
                pricingrulesListPricingrules = em.merge(pricingrulesListPricingrules);
                if (oldVehicleTypeIdOfPricingrulesListPricingrules != null) {
                    oldVehicleTypeIdOfPricingrulesListPricingrules.getPricingrulesList().remove(pricingrulesListPricingrules);
                    em.merge(oldVehicleTypeIdOfPricingrulesListPricingrules);
                }
            }
            for (Vehicle vehicleListVehicle : vehicletype.getVehicleList()) {
                Vehicletype oldVehicleTypeIdOfVehicleListVehicle = vehicleListVehicle.getVehicleTypeId();
                vehicleListVehicle.setVehicleTypeId(vehicletype);
                vehicleListVehicle = em.merge(vehicleListVehicle);
                if (oldVehicleTypeIdOfVehicleListVehicle != null) {
                    oldVehicleTypeIdOfVehicleListVehicle.getVehicleList().remove(vehicleListVehicle);
                    em.merge(oldVehicleTypeIdOfVehicleListVehicle);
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

    public List<Vehicletype> findVehicletypeEntities() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            cq.select(cq.from(Vehicletype.class));
            Query q = em.createQuery(cq);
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
    
}
