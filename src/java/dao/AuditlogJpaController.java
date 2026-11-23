package dao;

import constants.SQLCommands;
import dto.Auditlog;
import dto.Staff;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Join;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

/**
 * JPA controller for {@link Auditlog}.
 */
public class AuditlogJpaController extends BaseJpaDao<Auditlog, Integer> {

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
        super(emf, Auditlog.class);
    }

    private List<Predicate> buildPredicates(CriteriaBuilder cb, Root<Auditlog> root, AuditLogFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }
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
            predicates.add(cb.or(cb.like(cb.lower(root.get("targetType")), tq),
                    cb.like(cb.lower(root.get("targetId")), tq)));
        }
        if (filter.detailQuery != null && !filter.detailQuery.trim().isEmpty()) {
            predicates.add(cb.like(cb.lower(root.get("detail")), "%" + filter.detailQuery.trim().toLowerCase() + "%"));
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
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Auditlog> cq = cb.createQuery(Auditlog.class);
            Root<Auditlog> root = cq.from(Auditlog.class);
            cq.select(root);
            List<Predicate> predicates = buildPredicates(cb, root, filter);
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
                cq.orderBy(isAsc ? cb.asc(root.get("createdAt")) : cb.desc(root.get("createdAt")),
                        isAsc ? cb.asc(root.get("auditId")) : cb.desc(root.get("auditId")));
            }

            TypedQuery<Auditlog> query = em.createQuery(cq).setFirstResult(Math.max(0, firstResult));
            if (maxResults > 0) {
                query.setMaxResults(maxResults);
            }
            return query.getResultList();
        });
    }

    public int countDirectory(AuditLogFilter filter) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<Auditlog> root = cq.from(Auditlog.class);
            cq.select(cb.count(root));
            List<Predicate> predicates = buildPredicates(cb, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        });
    }

    public List<Auditlog> listForTarget(String targetType, String targetId) {
        return withEm(em -> em.createQuery(SQLCommands.AUDIT_FOR_TARGET, Auditlog.class)
                .setParameter("targetType", targetType)
                .setParameter("targetId", targetId)
                .getResultList());
    }

    public void record(Integer staffId, String action, String targetType, String targetId, String detail) {
        inTxVoid(em -> nativeUpdate(em, SQLCommands.INSERT_BOOKING_AUDIT, staffId, action, targetType, targetId, detail));
    }
}
