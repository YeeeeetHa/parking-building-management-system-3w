/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package dao;

import dao.exceptions.NonexistentEntityException;
import dao.exceptions.PreexistingEntityException;
import dto.Auditlog;
import java.io.Serializable;
import javax.persistence.Query;
import javax.persistence.EntityNotFoundException;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import dto.Staff;
import java.util.Date;
import java.util.ArrayList;
import java.util.List;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import constants.SQLCommands;

/**
 *
 * @author Walter Otter
 */
public class AuditlogJpaController implements Serializable {

    public static class AuditLogFilter {
        public String actorQuery;
        public String action;
        public String targetQuery;
        public String detailQuery;
        public Date startDate;
        public Date endDateExclusive;
        public String sortKey;
        public String sortDir;
    }

    public AuditlogJpaController(EntityManagerFactory emf) {
        this.emf = emf;
    }
    private EntityManagerFactory emf = null;

    public EntityManager getEntityManager() {
        return emf.createEntityManager();
    }

    public void create(Auditlog auditlog) throws PreexistingEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Staff staffId = auditlog.getStaffId();
            if (staffId != null) {
                staffId = em.getReference(staffId.getClass(), staffId.getStaffId());
                auditlog.setStaffId(staffId);
            }
            em.persist(auditlog);
            if (staffId != null) {
                staffId.getAuditlogList().add(auditlog);
                staffId = em.merge(staffId);
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            if (findAuditlog(auditlog.getAuditId()) != null) {
                throw new PreexistingEntityException("Auditlog " + auditlog + " already exists.", ex);
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void edit(Auditlog auditlog) throws NonexistentEntityException, Exception {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Auditlog persistentAuditlog = em.find(Auditlog.class, auditlog.getAuditId());
            Staff staffIdOld = persistentAuditlog.getStaffId();
            Staff staffIdNew = auditlog.getStaffId();
            if (staffIdNew != null) {
                staffIdNew = em.getReference(staffIdNew.getClass(), staffIdNew.getStaffId());
                auditlog.setStaffId(staffIdNew);
            }
            auditlog = em.merge(auditlog);
            if (staffIdOld != null && !staffIdOld.equals(staffIdNew)) {
                staffIdOld.getAuditlogList().remove(auditlog);
                staffIdOld = em.merge(staffIdOld);
            }
            if (staffIdNew != null && !staffIdNew.equals(staffIdOld)) {
                staffIdNew.getAuditlogList().add(auditlog);
                staffIdNew = em.merge(staffIdNew);
            }
            em.getTransaction().commit();
        } catch (Exception ex) {
            String msg = ex.getLocalizedMessage();
            if (msg == null || msg.length() == 0) {
                Integer id = auditlog.getAuditId();
                if (findAuditlog(id) == null) {
                    throw new NonexistentEntityException("The auditlog with id " + id + " no longer exists.");
                }
            }
            throw ex;
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public void destroy(Integer id) throws NonexistentEntityException {
        EntityManager em = null;
        try {
            em = getEntityManager();
            em.getTransaction().begin();
            Auditlog auditlog;
            try {
                auditlog = em.getReference(Auditlog.class, id);
                auditlog.getAuditId();
            } catch (EntityNotFoundException enfe) {
                throw new NonexistentEntityException("The auditlog with id " + id + " no longer exists.", enfe);
            }
            Staff staffId = auditlog.getStaffId();
            if (staffId != null) {
                staffId.getAuditlogList().remove(auditlog);
                staffId = em.merge(staffId);
            }
            em.remove(auditlog);
            em.getTransaction().commit();
        } finally {
            if (em != null) {
                em.close();
            }
        }
    }

    public List<Auditlog> findAuditlogEntities() {
        return findAuditlogEntities(true, -1, -1);
    }

    public List<Auditlog> findAuditlogEntities(int maxResults, int firstResult) {
        return findAuditlogEntities(false, maxResults, firstResult);
    }

    private List<Auditlog> findAuditlogEntities(boolean all, int maxResults, int firstResult) {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Auditlog> rt = cq.from(Auditlog.class);
            cq.select(rt);
            cq.orderBy(em.getCriteriaBuilder().desc(rt.get("createdAt")));
            Query q = em.createQuery(cq);
            if (!all) {
                q.setMaxResults(maxResults);
                q.setFirstResult(firstResult);
            }
            return q.getResultList();
        } finally {
            em.close();
        }
    }

    public Auditlog findAuditlog(Integer id) {
        EntityManager em = getEntityManager();
        try {
            return em.find(Auditlog.class, id);
        } finally {
            em.close();
        }
    }

    public int getAuditlogCount() {
        EntityManager em = getEntityManager();
        try {
            CriteriaQuery cq = em.getCriteriaBuilder().createQuery();
            Root<Auditlog> rt = cq.from(Auditlog.class);
            cq.select(em.getCriteriaBuilder().count(rt));
            Query q = em.createQuery(cq);
            return ((Long) q.getSingleResult()).intValue();
        } finally {
            em.close();
        }
    }

    private List<Predicate> buildPredicates(
            CriteriaBuilder cb,
            CriteriaQuery<?> cq,
            Root<Auditlog> root,
            AuditLogFilter filter) {
        List<Predicate> predicates = new ArrayList<>();
        if (filter == null) return predicates;

        if (filter.action != null && !filter.action.trim().isEmpty() && !"ALL".equalsIgnoreCase(filter.action.trim())) {
            predicates.add(cb.equal(cb.upper(root.get("action")), filter.action.trim().toUpperCase()));
        }

        if (filter.actorQuery != null && !filter.actorQuery.trim().isEmpty()) {
            String aq = "%" + filter.actorQuery.trim().toLowerCase() + "%";
            Join<Auditlog, Staff> staffJoin = root.join("staffId", JoinType.LEFT);
            Predicate nameLike = cb.like(cb.lower(staffJoin.get("name")), aq);
            Predicate emailLike = cb.like(cb.lower(staffJoin.get("email")), aq);
            if ("system".contains(filter.actorQuery.trim().toLowerCase())) {
                predicates.add(cb.or(nameLike, emailLike, cb.isNull(root.get("staffId"))));
            } else {
                predicates.add(cb.or(nameLike, emailLike));
            }
        }

        if (filter.targetQuery != null && !filter.targetQuery.trim().isEmpty()) {
            String tq = "%" + filter.targetQuery.trim().toLowerCase() + "%";
            Predicate typeLike = cb.like(cb.lower(root.get("targetType")), tq);
            Predicate idLike = cb.like(cb.lower(root.get("targetId")), tq);
            predicates.add(cb.or(typeLike, idLike));
        }

        if (filter.detailQuery != null && !filter.detailQuery.trim().isEmpty()) {
            String dq = "%" + filter.detailQuery.trim().toLowerCase() + "%";
            predicates.add(cb.like(cb.lower(root.get("detail")), dq));
        }

        if (filter.startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.startDate));
        }

        if (filter.endDateExclusive != null) {
            predicates.add(cb.lessThan(root.get("createdAt"), filter.endDateExclusive));
        }

        return predicates;
    }

    public List<Auditlog> findDirectoryPage(AuditLogFilter filter, int firstResult, int maxResults) {
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Auditlog> cq = cb.createQuery(Auditlog.class);
            Root<Auditlog> root = cq.from(Auditlog.class);
            cq.select(root);
            List<Predicate> predicates = buildPredicates(cb, cq, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }

            boolean isAsc = filter != null && "asc".equalsIgnoreCase(filter.sortDir);
            String sortKey = filter != null && filter.sortKey != null ? filter.sortKey.trim() : "createdAt";

            if ("auditId".equalsIgnoreCase(sortKey)) {
                cq.orderBy(isAsc ? cb.asc(root.get("auditId")) : cb.desc(root.get("auditId")));
            } else if ("action".equalsIgnoreCase(sortKey)) {
                cq.orderBy(isAsc ? cb.asc(root.get("action")) : cb.desc(root.get("action")), cb.desc(root.get("createdAt")));
            } else if ("targetType".equalsIgnoreCase(sortKey) || "target".equalsIgnoreCase(sortKey)) {
                cq.orderBy(isAsc ? cb.asc(root.get("targetType")) : cb.desc(root.get("targetType")), cb.desc(root.get("createdAt")));
            } else if ("detail".equalsIgnoreCase(sortKey)) {
                cq.orderBy(isAsc ? cb.asc(root.get("detail")) : cb.desc(root.get("detail")), cb.desc(root.get("createdAt")));
            } else if ("staffName".equalsIgnoreCase(sortKey) || "staff".equalsIgnoreCase(sortKey)) {
                Join<Auditlog, Staff> staffJoin = root.join("staffId", JoinType.LEFT);
                cq.orderBy(isAsc ? cb.asc(staffJoin.get("name")) : cb.desc(staffJoin.get("name")), cb.desc(root.get("createdAt")));
            } else {
                // Default: createdAt desc, auditId desc
                cq.orderBy(isAsc ? cb.asc(root.get("createdAt")) : cb.desc(root.get("createdAt")),
                           isAsc ? cb.asc(root.get("auditId")) : cb.desc(root.get("auditId")));
            }

            Query query = em.createQuery(cq);
            query.setFirstResult(Math.max(0, firstResult));
            if (maxResults > 0) {
                query.setMaxResults(maxResults);
            }
            @SuppressWarnings("unchecked")
            List<Auditlog> results = query.getResultList();
            return results;
        } finally {
            em.close();
        }
    }

    public int countDirectory(AuditLogFilter filter) {
        EntityManager em = getEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<Auditlog> root = cq.from(Auditlog.class);
            cq.select(cb.count(root));
            List<Predicate> predicates = buildPredicates(cb, cq, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        } finally {
            em.close();
        }
    }

    /**
     * Lists audit entries attached to one target.
     *
     * @param targetType the target type
     * @param targetId the target identifier
     * @return audit entries ordered by creation time
     */
    public List<Auditlog> listForTarget(String targetType, String targetId) {
        EntityManager em = getEntityManager();
        try {
            return em.createQuery(SQLCommands.AUDIT_FOR_TARGET, Auditlog.class)
                    .setParameter("targetType", targetType)
                    .setParameter("targetId", targetId)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    /**
     * Records a booking-related action without exposing persistence details to
     * the controller layer. Uses {@link SQLCommands#INSERT_BOOKING_AUDIT}.
     *
     * @param staffId the staff member that performed the action, or {@code null}
     * @param action the audit action code
     * @param targetType the affected entity type
     * @param targetId the affected entity identifier
     * @param detail optional human-readable context
     */
    public void record(Integer staffId, String action, String targetType, String targetId, String detail) {
        recordWithQuery(SQLCommands.INSERT_BOOKING_AUDIT, staffId, action, targetType, targetId, detail);
    }

    /**

     * Inserts an audit record using a centralized native SQL constant.
     *
     * @param queryText the native insert query to execute
     * @param staffId the staff member that performed the action, or {@code null}
     * @param action the audit action code
     * @param targetType the affected entity type
     * @param targetId the affected entity identifier
     * @param detail optional human-readable context
     */
    private void recordWithQuery(String queryText, Integer staffId, String action, String targetType,
            String targetId, String detail) {
        EntityManager em = getEntityManager();
        try {
            em.getTransaction().begin();
            Query query = em.createNativeQuery(queryText);
            query.setParameter(1, staffId);
            query.setParameter(2, action);
            query.setParameter(3, targetType);
            query.setParameter(4, targetId);
            query.setParameter(5, detail);
            query.executeUpdate();
            em.getTransaction().commit();
        } catch (RuntimeException exception) {
            if (em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            throw exception;
        } finally {
            em.close();
        }
    }
    
}
