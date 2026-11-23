package dao;

import dto.Shifttemplate;
import java.util.Date;
import java.util.List;
import javax.persistence.CacheRetrieveMode;
import javax.persistence.CacheStoreMode;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;

/**
 * Data access for {@code Shift_template}.
 */
public class ShifttemplateJpaController extends BaseJpaDao<Shifttemplate, Integer> {

    public ShifttemplateJpaController(EntityManagerFactory emf) {
        super(emf, Shifttemplate.class);
    }

    private void evictCache() {
        if (emf != null && emf.getCache() != null) {
            emf.getCache().evict(Shifttemplate.class);
        }
    }

    public Shifttemplate find(Integer id) {
        if (id == null) {
            return null;
        }
        evictCache();
        return withEm(em -> {
            Shifttemplate template = em.find(Shifttemplate.class, id);
            if (template != null) {
                em.refresh(template);
            }
            return template;
        });
    }

    public List<Shifttemplate> list(boolean activeOnly) {
        evictCache();
        return withEm(em -> {
            String jpql = "SELECT t FROM Shifttemplate t"
                    + (activeOnly ? " WHERE t.isActive = :active" : "")
                    + " ORDER BY t.sortOrder ASC, t.name ASC";
            TypedQuery<Shifttemplate> query = em.createQuery(jpql, Shifttemplate.class)
                    .setHint("javax.persistence.cache.retrieveMode", CacheRetrieveMode.BYPASS)
                    .setHint("javax.persistence.cache.storeMode", CacheStoreMode.REFRESH);
            if (activeOnly) {
                query.setParameter("active", Boolean.TRUE);
            }
            return query.getResultList();
        });
    }

    public int countActive() {
        Long count = querySingle("SELECT COUNT(t) FROM Shifttemplate t WHERE t.isActive = ?1", Long.class, Boolean.TRUE);
        return count == null ? 0 : count.intValue();
    }

    public Integer maxSortOrder() {
        return querySingle("SELECT MAX(t.sortOrder) FROM Shifttemplate t", Integer.class);
    }

    public boolean nameTakenByActive(String name, Integer excludeId) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        String normalized = name.trim().toLowerCase();
        Long count = excludeId != null
                ? querySingle("SELECT COUNT(t) FROM Shifttemplate t WHERE t.isActive = ?1 AND LOWER(t.name) = ?2 AND t.shiftTemplateId <> ?3",
                        Long.class, Boolean.TRUE, normalized, excludeId)
                : querySingle("SELECT COUNT(t) FROM Shifttemplate t WHERE t.isActive = ?1 AND LOWER(t.name) = ?2",
                        Long.class, Boolean.TRUE, normalized);
        return count != null && count.longValue() > 0L;
    }

    public Shifttemplate create(String name, Date startTime, Date endTime, boolean crossesMidnight, int sortOrder) {
        Date now = new Date();
        Shifttemplate template = new Shifttemplate();
        template.setName(name);
        template.setStartTime(startTime);
        template.setEndTime(endTime);
        template.setCrossesMidnight(Boolean.valueOf(crossesMidnight));
        template.setSortOrder(Integer.valueOf(sortOrder));
        template.setIsActive(Boolean.TRUE);
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        persistEntity(template);
        evictCache();
        return find(template.getShiftTemplateId());
    }

    public Shifttemplate update(Integer id, String name, Date startTime, Date endTime,
            boolean crossesMidnight, int sortOrder, Boolean isActive) {
        Shifttemplate updated = inTx(em -> {
            Shifttemplate template = em.find(Shifttemplate.class, id);
            if (template == null) {
                em.getTransaction().rollback();
                return null;
            }
            template.setName(name);
            template.setStartTime(startTime);
            template.setEndTime(endTime);
            template.setCrossesMidnight(Boolean.valueOf(crossesMidnight));
            template.setSortOrder(Integer.valueOf(sortOrder));
            if (isActive != null) {
                template.setIsActive(isActive);
            }
            template.setUpdatedAt(new Date());
            return em.merge(template);
        });
        if (updated == null) {
            return null;
        }
        evictCache();
        return find(id);
    }

    public Shifttemplate deactivate(Integer id) {
        Shifttemplate updated = inTx(em -> {
            Shifttemplate template = em.find(Shifttemplate.class, id);
            if (template == null) {
                em.getTransaction().rollback();
                return null;
            }
            template.setIsActive(Boolean.FALSE);
            template.setUpdatedAt(new Date());
            return em.merge(template);
        });
        if (updated == null) {
            return null;
        }
        evictCache();
        return find(id);
    }
}
