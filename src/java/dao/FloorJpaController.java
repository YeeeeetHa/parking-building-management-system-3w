package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Floor;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for Floor entity.
 */
public class FloorJpaController extends BaseJpaDao<Floor, Integer> {

    public FloorJpaController(EntityManagerFactory emf) {
        super(emf, Floor.class);
    }

    public void create(Floor floor) throws PreexistingEntityException, Exception {
        try {
            persistEntity(floor);
        } catch (Exception ex) {
            if (floor.getFloorId() != null && findFloor(floor.getFloorId()) != null) {
                throw new PreexistingEntityException("Floor " + floor + " already exists.", ex);
            }
            throw ex;
        }
    }

    public void edit(Floor floor) throws NonexistentEntityException, Exception {
        try {
            mergeEntity(floor);
        } catch (Exception ex) {
            Integer id = floor.getFloorId();
            if (id == null || findFloor(id) == null) {
                throw new NonexistentEntityException("The floor with id " + id + " no longer exists.");
            }
            throw ex;
        }
    }

    public void destroy(Integer id) throws NonexistentEntityException {
        boolean removed = inTx(em -> {
            Floor floor = em.find(Floor.class, id);
            if (floor == null) {
                return false;
            }
            long areaCount = querySingle(em,
                    "SELECT COUNT(a) FROM Parkingarea a WHERE a.floorId.floorId = ?1",
                    Long.class, id);
            if (areaCount > 0) {
                throw new IllegalStateException("Cannot delete floor with id " + id + " while areas are still assigned.");
            }
            em.remove(floor);
            return true;
        });
        if (!removed) {
            throw new NonexistentEntityException("The floor with id " + id + " no longer exists.");
        }
    }

    public List<Floor> findFloorEntities() {
        return findAllEntities();
    }

    public Floor findFloor(Integer id) {
        return findById(id);
    }
}
