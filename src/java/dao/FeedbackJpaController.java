package dao;

import dto.Staff;
import dto.SupportCase;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.persistence.EntityManagerFactory;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Expression;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

/**
 * JPA controller for feedback entries stored in {@link SupportCase} ({@code case_category = 'FEEDBACK'}).
 */
public class FeedbackJpaController extends BaseJpaDao<SupportCase, Integer> {

    public FeedbackJpaController(EntityManagerFactory emf) {
        super(emf, SupportCase.class);
    }

    public SupportCase findFeedback(Integer id) {
        SupportCase sc = findById(id);
        return sc != null && "FEEDBACK".equalsIgnoreCase(sc.getCaseCategory()) ? sc : null;
    }

    public static class FeedbackFilter {
        public String status;
        public String type;
        public Date startDate;
        public Date endExclusive;
        public String sort;
    }

    public int countDirectory(FeedbackFilter filter) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<SupportCase> root = cq.from(SupportCase.class);
            cq.select(cb.count(root));
            List<Predicate> predicates = directoryPredicates(cb, root, filter);
            cq.where(predicates.toArray(new Predicate[0]));
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        });
    }

    public List<SupportCase> findDirectoryPage(FeedbackFilter filter, int firstResult, int maxResults) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<SupportCase> cq = cb.createQuery(SupportCase.class);
            Root<SupportCase> root = cq.from(SupportCase.class);
            cq.select(root);
            List<Predicate> predicates = directoryPredicates(cb, root, filter);
            cq.where(predicates.toArray(new Predicate[0]));
            applySort(cb, cq, root, filter == null ? null : filter.sort);
            return em.createQuery(cq)
                    .setFirstResult(Math.max(0, firstResult))
                    .setMaxResults(Math.max(1, maxResults))
                    .getResultList();
        });
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, Root<SupportCase> root, FeedbackFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        predicates.add(cb.equal(cb.upper(root.<String>get("caseCategory")), "FEEDBACK"));
        if (filter == null) {
            return predicates;
        }
        List<String> statusAliases = statusAliases(filter.status);
        if (!statusAliases.isEmpty()) {
            Expression<String> statusExpr = cb.upper(cb.coalesce(root.<String>get("status"), cb.literal("")));
            predicates.add(statusExpr.in(statusAliases));
        }
        if (filter.type != null && !filter.type.trim().isEmpty()) {
            String pattern = "%" + escapeLike(filter.type.trim().toLowerCase(Locale.ROOT)) + "%";
            Expression<String> typeExpr = cb.lower(cb.coalesce(root.<String>get("caseType"), cb.literal("")));
            predicates.add(cb.like(typeExpr, pattern, '\\'));
        }
        if (filter.startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.<Date>get("createdAt"), filter.startDate));
        }
        if (filter.endExclusive != null) {
            predicates.add(cb.lessThan(root.<Date>get("createdAt"), filter.endExclusive));
        }
        return predicates;
    }

    private void applySort(CriteriaBuilder cb, CriteriaQuery<SupportCase> cq, Root<SupportCase> root, String sort) {
        String normalized = sort == null ? "id" : sort.trim().toLowerCase(Locale.ROOT);
        if ("newest".equals(normalized)) {
            cq.orderBy(cb.desc(root.get("createdAt")), cb.desc(root.get("caseId")));
        } else if ("oldest".equals(normalized)) {
            cq.orderBy(cb.asc(root.get("createdAt")), cb.asc(root.get("caseId")));
        } else {
            cq.orderBy(cb.asc(root.get("caseId")));
        }
    }

    private static List<String> statusAliases(String status) {
        if (status == null) {
            return new ArrayList<String>();
        }
        String target = status.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if (target.isEmpty() || "ALL".equals(target)) {
            return new ArrayList<String>();
        }
        Set<String> aliases = new LinkedHashSet<String>();
        aliases.add(target);
        if ("OPEN".equals(target) || "PENDING".equals(target) || "NEW".equals(target)) {
            aliases.add("OPEN");
        } else if ("PROCESSING".equals(target) || "IN_PROGRESS".equals(target)) {
            aliases.add("IN_PROGRESS");
        } else if ("CONFIRMED".equals(target) || "RESOLVED".equals(target) || "COMPLETED".equals(target)) {
            aliases.addAll(Arrays.asList("RESOLVED", "CLOSED"));
        }
        return new ArrayList<String>(aliases);
    }

    public List<SupportCase> findFeedbackByCustomerId(Integer customerId) {
        return queryList(
                "SELECT f FROM SupportCase f WHERE f.caseCategory = 'FEEDBACK' AND f.customer.customerId = ?1 "
                + "ORDER BY f.createdAt DESC, f.caseId DESC",
                SupportCase.class, customerId);
    }

    public Integer createFeedback(SupportCase feedback) {
        Date now = new Date();
        feedback.setCaseCategory("FEEDBACK");
        feedback.setBooking(null);
        feedback.setPass(null);
        feedback.setTicket(null);
        feedback.setCreatedAt(now);
        feedback.setUpdatedAt(now);
        feedback.setStatus("OPEN");
        if (feedback.getPriority() == null || feedback.getPriority().trim().isEmpty()) {
            feedback.setPriority("MEDIUM");
        } else {
            feedback.setPriority(normalizePriority(feedback.getPriority()));
        }
        persistEntity(feedback);
        return feedback.getCaseId();
    }

    public SupportCase updateFeedbackStatus(Integer feedbackId, String status, String staffNote, String severity, Staff handledBy) {
        return inTx(em -> {
            SupportCase feedback = em.find(SupportCase.class, feedbackId);
            if (feedback == null || !"FEEDBACK".equalsIgnoreCase(feedback.getCaseCategory())) {
                em.getTransaction().rollback();
                return null;
            }
            String dbStatus = normalizeStatus(status);
            feedback.setStatus(dbStatus);
            feedback.setStaffNote(staffNote);
            if (severity != null && !severity.trim().isEmpty()) {
                feedback.setPriority(normalizePriority(severity));
            }
            if (handledBy != null && handledBy.getStaffId() != null) {
                feedback.setHandledByStaff(em.getReference(Staff.class, handledBy.getStaffId()));
            }
            feedback.setUpdatedAt(new Date());
            if (("RESOLVED".equals(dbStatus) || "REJECTED".equals(dbStatus) || "CLOSED".equals(dbStatus))
                    && feedback.getResolvedAt() == null) {
                feedback.setResolvedAt(new Date());
            }
            return feedback;
        });
    }

    public static String normalizeStatus(String status) {
        if (status == null) return "OPEN";
        String u = status.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        if ("NEW".equals(u) || "PENDING".equals(u)) return "OPEN";
        if ("PROCESSING".equals(u)) return "IN_PROGRESS";
        if ("CONFIRMED".equals(u) || "COMPLETED".equals(u)) return "RESOLVED";
        if ("OPEN".equals(u) || "IN_PROGRESS".equals(u) || "RESOLVED".equals(u)
                || "REJECTED".equals(u) || "CLOSED".equals(u) || "ESCALATED".equals(u)) {
            return u;
        }
        return "OPEN";
    }

    public static String normalizePriority(String priority) {
        if (priority == null) return "MEDIUM";
        String u = priority.trim().toUpperCase(Locale.ROOT);
        if ("LOW".equals(u) || "MEDIUM".equals(u) || "HIGH".equals(u) || "CRITICAL".equals(u)) {
            return u;
        }
        return "MEDIUM";
    }
}
