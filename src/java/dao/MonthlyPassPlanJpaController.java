package dao;

import dao.exceptions.NonexistentEntityException;
import dto.MonthlyPassPlan;
import java.util.List;
import javax.persistence.EntityManagerFactory;

/**
 * JPA controller for managing {@link MonthlyPassPlan} entity persistence.
 */
public class MonthlyPassPlanJpaController extends BaseJpaDao<MonthlyPassPlan, Integer> {

    public MonthlyPassPlanJpaController(EntityManagerFactory emf) {
        super(emf, MonthlyPassPlan.class);
    }

    public void create(MonthlyPassPlan plan) {
        persistEntity(plan);
    }

    public void edit(MonthlyPassPlan plan) throws NonexistentEntityException {
        try {
            mergeEntity(plan);
        } catch (Exception ex) {
            Integer id = plan.getPlanId();
            if (findMonthlyPassPlan(id) == null) {
                throw new NonexistentEntityException("The monthly pass plan with id " + id + " no longer exists.");
            }
            throw ex;
        }
    }

    public List<MonthlyPassPlan> findMonthlyPassPlanEntities() {
        return findAllEntities();
    }

    public MonthlyPassPlan findMonthlyPassPlan(Integer id) {
        return findById(id);
    }

    public List<MonthlyPassPlan> findActivePlans() {
        return queryList("SELECT p FROM MonthlyPassPlan p WHERE p.isActive = true", MonthlyPassPlan.class);
    }
}
