package dao;

import dto.VehicleOwnershipHistory;
import java.util.Collections;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for managing VehicleOwnershipHistory entities.
 */
public class VehicleOwnershipHistoryJpaController extends BaseJpaDao<VehicleOwnershipHistory, Integer> {

    public VehicleOwnershipHistoryJpaController(EntityManagerFactory emf) {
        super(emf, VehicleOwnershipHistory.class);
    }

    public List<VehicleOwnershipHistory> findHistoryByVehicle(Integer vehicleId) {
        return withEm(em -> em.createNamedQuery("VehicleOwnershipHistory.findByVehicleId", VehicleOwnershipHistory.class)
                .setParameter("vehicleId", vehicleId)
                .getResultList());
    }

    /**
     * Loads ownership history for many vehicles in one query, newest change first per vehicle.
     */
    public List<VehicleOwnershipHistory> findHistoryByVehicleIds(List<Integer> vehicleIds) {
        if (vehicleIds == null || vehicleIds.isEmpty()) {
            return Collections.emptyList();
        }
        return withEm(em -> em.createQuery(
                "SELECT h FROM VehicleOwnershipHistory h WHERE h.vehicle.vehicleId IN :ids "
                + "ORDER BY h.vehicle.vehicleId ASC, h.changedAt DESC",
                VehicleOwnershipHistory.class)
                .setParameter("ids", vehicleIds)
                .getResultList());
    }
}
