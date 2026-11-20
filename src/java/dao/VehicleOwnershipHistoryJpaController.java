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
}
