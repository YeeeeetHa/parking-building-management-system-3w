package dao;

import dto.VehicleOwnershipHistory;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.Query;

/**
 * JPA controller for managing VehicleOwnershipHistory entities.
 * Handles persisting ownership transfer records and queries.
 */
public class VehicleOwnershipHistoryJpaController implements Serializable {

    private EntityManagerFactory emf = null;

    public VehicleOwnershipHistoryJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public void create(VehicleOwnershipHistory history) throws Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            if (history.getVehicle() != null) {
                history.setVehicle(em.getReference(history.getVehicle().getClass(), history.getVehicle().getVehicleId()));
            }
            if (history.getOldCustomer() != null) {
                history.setOldCustomer(em.getReference(history.getOldCustomer().getClass(), history.getOldCustomer().getCustomerId()));
            }
            if (history.getNewCustomer() != null) {
                history.setNewCustomer(em.getReference(history.getNewCustomer().getClass(), history.getNewCustomer().getCustomerId()));
            }
            em.persist(history);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<VehicleOwnershipHistory> findHistoryByVehicle(Integer vehicleId) {
        EntityManager em = getEntityManager();
        try {
            Query q = em.createNamedQuery("VehicleOwnershipHistory.findByVehicleId", VehicleOwnershipHistory.class);
            q.setParameter("vehicleId", vehicleId);
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Loads ownership history for many vehicles in one query, newest change first per vehicle.
     */
    public List<VehicleOwnershipHistory> findHistoryByVehicleIds(List<Integer> vehicleIds) {
        if (vehicleIds == null || vehicleIds.isEmpty()) {
            return Collections.emptyList();
        }
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(
                    "SELECT h FROM VehicleOwnershipHistory h WHERE h.vehicle.vehicleId IN :ids ORDER BY h.vehicle.vehicleId ASC, h.changedAt DESC",
                    VehicleOwnershipHistory.class)
                    .setParameter("ids", vehicleIds)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    public List<VehicleOwnershipHistory> findHistoryByCustomer(Integer customerId) {
        EntityManager em = getEntityManager();
        try {
            Query q = em.createQuery("SELECT v FROM VehicleOwnershipHistory v WHERE v.oldCustomer.customerId = :customerId OR v.newCustomer.customerId = :customerId", VehicleOwnershipHistory.class);
            q.setParameter("customerId", customerId);
            return q.getResultList();
        } finally {
            em.close();
        }
    }
}
