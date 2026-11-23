package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Building;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for Building entity.
 */
public class BuildingJpaController extends BaseJpaDao<Building, Integer> {

    public BuildingJpaController(EntityManagerFactory emf) {
        super(emf, Building.class);
    }

    public void create(Building building) throws PreexistingEntityException, Exception {
        try {
            persistEntity(building);
        } catch (Exception ex) {
            if (building.getBuildingId() != null && findBuilding(building.getBuildingId()) != null) {
                throw new PreexistingEntityException("Building " + building + " already exists.", ex);
            }
            throw ex;
        }
    }

    public void edit(Building building) throws NonexistentEntityException, Exception {
        try {
            mergeEntity(building);
        } catch (Exception ex) {
            Integer id = building.getBuildingId();
            if (id == null || findBuilding(id) == null) {
                throw new NonexistentEntityException("The building with id " + id + " no longer exists.");
            }
            throw ex;
        }
    }

    public void destroy(Integer id) throws NonexistentEntityException, IllegalStateException {
        boolean removed = inTx(em -> {
            Building building = em.find(Building.class, id);
            if (building == null) {
                return false;
            }
            long floorCount = querySingle(em,
                    "SELECT COUNT(f) FROM Floor f WHERE f.buildingId.buildingId = ?1",
                    Long.class, id);
            if (floorCount > 0) {
                throw new IllegalStateException("Cannot delete building with id " + id + " because floors are still assigned to it.");
            }
            em.remove(building);
            return true;
        });
        if (!removed) {
            throw new NonexistentEntityException("The building with id " + id + " no longer exists.");
        }
    }

    public List<Building> findBuildingEntities() {
        return findAllEntities();
    }

    public Building findBuilding(Integer id) {
        return findById(id);
    }

    public Building findBuildingByCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return null;
        }
        return queryFirst("SELECT b FROM Building b WHERE b.code = ?1", Building.class, code.trim());
    }
}
