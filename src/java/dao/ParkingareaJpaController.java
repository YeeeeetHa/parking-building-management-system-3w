package dao;

import dao.exceptions.IllegalOrphanException;
import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Floor;
import dto.Parkingarea;
import java.util.Collections;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for managing {@link Parkingarea} entity persistence.
 */
public class ParkingareaJpaController extends BaseJpaDao<Parkingarea, Integer> {

    public ParkingareaJpaController(EntityManagerFactory emf) {
        super(emf, Parkingarea.class);
    }

    public void create(Parkingarea parkingarea) throws PreexistingEntityException, Exception {
        try {
            inTxVoid(em -> {
                if (parkingarea.getFloorId() != null && parkingarea.getFloorId().getFloorId() != null) {
                    parkingarea.setFloorId(em.getReference(Floor.class, parkingarea.getFloorId().getFloorId()));
                }
                em.persist(parkingarea);
            });
        } catch (Exception ex) {
            if (parkingarea.getAreaId() != null && findParkingarea(parkingarea.getAreaId()) != null) {
                throw new PreexistingEntityException("Parkingarea " + parkingarea + " already exists.", ex);
            }
            throw ex;
        }
    }

    public void edit(Parkingarea parkingarea) throws IllegalOrphanException, NonexistentEntityException, Exception {
        try {
            inTxVoid(em -> {
                if (parkingarea.getFloorId() != null && parkingarea.getFloorId().getFloorId() != null) {
                    parkingarea.setFloorId(em.getReference(Floor.class, parkingarea.getFloorId().getFloorId()));
                }
                em.merge(parkingarea);
            });
        } catch (Exception ex) {
            Integer id = parkingarea.getAreaId();
            if (id == null || findParkingarea(id) == null) {
                throw new NonexistentEntityException("The parkingarea with id " + id + " no longer exists.");
            }
            throw ex;
        }
    }

    public void destroy(Integer id) throws IllegalOrphanException, NonexistentEntityException {
        int status = inTx(em -> {
            Parkingarea area = em.find(Parkingarea.class, id);
            if (area == null) {
                return -1;
            }
            long slotCount = querySingle(em,
                    "SELECT COUNT(s) FROM Parkingslot s WHERE s.areaId.areaId = ?1",
                    Long.class, id);
            if (slotCount > 0) {
                return -2;
            }
            em.remove(area);
            return 0;
        });
        if (status == -1) {
            throw new NonexistentEntityException("The parkingarea with id " + id + " no longer exists.");
        }
        if (status == -2) {
            throw new IllegalOrphanException(Collections.singletonList(
                    "Cannot destroy Parkingarea " + id + " while parking slots remain linked."));
        }
    }

    public List<Parkingarea> findParkingareaEntities() {
        return findAllEntities();
    }

    public Parkingarea findParkingarea(Integer id) {
        return findById(id);
    }
}
