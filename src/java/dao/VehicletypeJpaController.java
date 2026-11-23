package dao;

import dao.exceptions.PreexistingEntityException;
import dto.Vehicletype;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for Vehicletype entity.
 */
public class VehicletypeJpaController extends BaseJpaDao<Vehicletype, Integer> {

    public VehicletypeJpaController(EntityManagerFactory emf) {
        super(emf, Vehicletype.class);
    }

    public void create(Vehicletype vehicletype) throws PreexistingEntityException, Exception {
        try {
            persistEntity(vehicletype);
        } catch (Exception ex) {
            if (vehicletype.getVehicleTypeId() != null && findVehicletype(vehicletype.getVehicleTypeId()) != null) {
                throw new PreexistingEntityException("Vehicletype " + vehicletype + " already exists.", ex);
            }
            throw ex;
        }
    }

    public List<Vehicletype> findVehicletypeEntities() {
        return findAllEntities();
    }

    public Vehicletype findVehicletype(Integer id) {
        return findById(id);
    }
}
