package dao;

import dto.Shifttemplate;
import java.io.Serializable;
import java.util.Date;
import java.util.List;
import javax.persistence.CacheRetrieveMode;
import javax.persistence.CacheStoreMode;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;

/**
 * Data access for {@code Shift_template}.
 */
public class ShifttemplateJpaController implements Serializable {

    private static final long serialVersionUID = 1L;

    private final EntityManagerFactory emf;

    public ShifttemplateJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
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
        EntityManager em = getEntityManager();
        try {
            Shifttemplate template = em.find(Shifttemplate.class, id);
            if (template != null) {
                em.refresh(template);
            }
            return template;
        } finally {
            em.close();
        }
    }

    public List<Shifttemplate> list(boolean activeOnly) {
        evictCache();
        EntityManager em = getEntityManager();
        try {
            String jpql = "SELECT t FROM Shifttemplate t";
            if (activeOnly) {
                jpql += " WHERE t.isActive = :active";
            }
            jpql += " ORDER BY t.sortOrder ASC, t.name ASC";
            TypedQuery<Shifttemplate> query = em.createQuery(jpql, Shifttemplate.class);
            query.setHint("javax.persistence.cache.retrieveMode", CacheRetrieveMode.BYPASS);
            query.setHint("javax.persistence.cache.storeMode", CacheStoreMode.REFRESH);
            if (activeOnly) {
                query.setParameter("active", Boolean.TRUE);
            }
            return query.getResultList();
        } finally {
            em.close();
        }
    }

    public int countActive() {
        EntityManager em = getEntityManager();
        try {
            Long count = em.createQuery(
                    "SELECT COUNT(t) FROM Shifttemplate t WHERE t.isActive = :active",
                    Long.class)
                    .setParameter("active", Boolean.TRUE)
                    .getSingleResult();
            return count == null ? 0 : count.intValue();
        } finally {
            em.close();
        }
    }

    public Integer maxSortOrder() {
        EntityManager em = getEntityManager();
        try {
            Integer max = em.createQuery(
                    "SELECT MAX(t.sortOrder) FROM Shifttemplate t",
                    Integer.class)
                    .getSingleResult();
            return max;
        } finally {
            em.close();
        }
    }

    public boolean nameTakenByActive(String name, Integer excludeId) {
        if (name == null || name.trim().isEmpty()) {
            return false;
        }
        EntityManager em = getEntityManager();
        try {
            String jpql = "SELECT COUNT(t) FROM Shifttemplate t "
                    + "WHERE t.isActive = :active AND LOWER(t.name) = :name";
            if (excludeId != null) {
                jpql += " AND t.shiftTemplateId <> :excludeId";
            }
            TypedQuery<Long> query = em.createQuery(jpql, Long.class);
            query.setParameter("active", Boolean.TRUE);
            query.setParameter("name", name.trim().toLowerCase());
            if (excludeId != null) {
                query.setParameter("excludeId", excludeId);
            }
            Long count = query.getSingleResult();
            return count != null && count.longValue() > 0L;
        } finally {
            em.close();
        }
    }

    public boolean exactHoursTakenByActive(Date startTime, Date endTime, boolean crossesMidnight,
            Integer excludeId) {
        if (startTime == null || endTime == null) {
            return false;
        }
        EntityManager em = getEntityManager();
        try {
            String jpql = "SELECT COUNT(t) FROM Shifttemplate t "
                    + "WHERE t.isActive = :active "
                    + "AND t.startTime = :startTime AND t.endTime = :endTime "
                    + "AND t.crossesMidnight = :crossesMidnight";
            if (excludeId != null) {
                jpql += " AND t.shiftTemplateId <> :excludeId";
            }
            TypedQuery<Long> query = em.createQuery(jpql, Long.class);
            query.setParameter("active", Boolean.TRUE);
            query.setParameter("startTime", startTime);
            query.setParameter("endTime", endTime);
            query.setParameter("crossesMidnight", Boolean.valueOf(crossesMidnight));
            if (excludeId != null) {
                query.setParameter("excludeId", excludeId);
            }
            Long count = query.getSingleResult();
            return count != null && count.longValue() > 0L;
        } finally {
            em.close();
        }
    }

    public Shifttemplate create(String name, Date startTime, Date endTime, boolean crossesMidnight,
            int sortOrder) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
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
            em.persist(template);
            em.getTransaction().commit();
            evictCache();
            return find(template.getShiftTemplateId());
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    public Shifttemplate update(Integer id, String name, Date startTime, Date endTime,
            boolean crossesMidnight, int sortOrder, Boolean isActive) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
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
            em.merge(template);
            em.getTransaction().commit();
            evictCache();
            return find(id);
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }

    public Shifttemplate deactivate(Integer id) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Shifttemplate template = em.find(Shifttemplate.class, id);
            if (template == null) {
                em.getTransaction().rollback();
                return null;
            }
            template.setIsActive(Boolean.FALSE);
            template.setUpdatedAt(new Date());
            em.merge(template);
            em.getTransaction().commit();
            evictCache();
            return find(id);
        } catch (RuntimeException ex) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw ex;
        } finally {
            em.close();
        }
    }
}
