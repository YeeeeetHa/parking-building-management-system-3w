package dao;

import dto.Feedback;
import dto.Staff;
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
 * JPA controller for managing {@link Feedback} entities.
 */
public class FeedbackJpaController extends BaseJpaDao<Feedback, Integer> {

    public FeedbackJpaController(EntityManagerFactory emf) {
        super(emf, Feedback.class);
    }

    public Feedback findFeedback(Integer id) {
        return findById(id);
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
            Root<Feedback> feedback = cq.from(Feedback.class);
            cq.select(cb.count(feedback));
            List<Predicate> predicates = directoryPredicates(cb, feedback, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        });
    }

    public List<Feedback> findDirectoryPage(FeedbackFilter filter, int firstResult, int maxResults) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Feedback> cq = cb.createQuery(Feedback.class);
            Root<Feedback> feedback = cq.from(Feedback.class);
            cq.select(feedback);
            List<Predicate> predicates = directoryPredicates(cb, feedback, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            applySort(cb, cq, feedback, filter == null ? null : filter.sort);
            return em.createQuery(cq)
                    .setFirstResult(Math.max(0, firstResult))
                    .setMaxResults(Math.max(1, maxResults))
                    .getResultList();
        });
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, Root<Feedback> feedback, FeedbackFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }
        List<String> statusAliases = statusAliases(filter.status);
        if (!statusAliases.isEmpty()) {
            Expression<String> statusExpr = cb.lower(cb.coalesce(feedback.<String>get("status"), cb.literal("")));
            predicates.add(statusExpr.in(statusAliases));
        }
        if (filter.type != null && !filter.type.trim().isEmpty()) {
            String pattern = "%" + escapeLike(filter.type.trim().toLowerCase(Locale.ROOT)) + "%";
            Expression<String> typeExpr = cb.lower(cb.coalesce(feedback.<String>get("feedbackType"), cb.literal("")));
            predicates.add(cb.like(typeExpr, pattern, '\\'));
        }
        if (filter.startDate != null) {
            predicates.add(cb.greaterThanOrEqualTo(feedback.<Date>get("createdAt"), filter.startDate));
        }
        if (filter.endExclusive != null) {
            predicates.add(cb.lessThan(feedback.<Date>get("createdAt"), filter.endExclusive));
        }
        return predicates;
    }

    private void applySort(CriteriaBuilder cb, CriteriaQuery<Feedback> cq, Root<Feedback> feedback, String sort) {
        String normalized = sort == null ? "id" : sort.trim().toLowerCase(Locale.ROOT);
        if ("newest".equals(normalized)) {
            cq.orderBy(cb.desc(feedback.get("createdAt")), cb.desc(feedback.get("feedbackId")));
        } else if ("oldest".equals(normalized)) {
            cq.orderBy(cb.asc(feedback.get("createdAt")), cb.asc(feedback.get("feedbackId")));
        } else {
            cq.orderBy(cb.asc(feedback.get("feedbackId")));
        }
    }

    private static List<String> statusAliases(String status) {
        if (status == null) {
            return new ArrayList<String>();
        }
        String target = status.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        if (target.isEmpty() || "all".equals(target)) {
            return new ArrayList<String>();
        }
        Set<String> aliases = new LinkedHashSet<String>();
        aliases.add(target);
        aliases.add(target.replace('_', '-'));
        if ("open".equals(target) || "pending".equals(target)) {
            aliases.addAll(Arrays.asList("open", "new", "pending"));
        } else if ("processing".equals(target) || "in_progress".equals(target)) {
            aliases.addAll(Arrays.asList("processing", "in_progress", "in-progress"));
        } else if ("confirmed".equals(target) || "resolved".equals(target)) {
            aliases.addAll(Arrays.asList("confirmed", "resolved", "closed", "completed"));
        }
        return new ArrayList<String>(aliases);
    }

    public List<Feedback> findFeedbackByCustomerId(Integer customerId) {
        return queryList(
                "SELECT f FROM Feedback f WHERE f.customer.customerId = ?1 ORDER BY f.createdAt DESC, f.feedbackId DESC",
                Feedback.class, customerId);
    }

    public Integer createFeedback(Feedback feedback) {
        feedback.setCreatedAt(new Date());
        feedback.setStatus("Open");
        persistEntity(feedback);
        return feedback.getFeedbackId();
    }

    public Feedback updateFeedbackStatus(Integer feedbackId, String status, String staffNote, String severity, Staff handledBy) {
        return inTx(em -> {
            Feedback feedback = em.find(Feedback.class, feedbackId);
            if (feedback == null) {
                em.getTransaction().rollback();
                return null;
            }
            feedback.setStatus(status);
            feedback.setStaffNote(staffNote);
            if (severity != null && !severity.trim().isEmpty()) {
                feedback.setSeverity(severity.trim());
            }
            if (handledBy != null) {
                feedback.setHandledBy(handledBy);
            }
            feedback.setUpdatedAt(new Date());
            if (("Confirmed".equalsIgnoreCase(status) || "Rejected".equalsIgnoreCase(status))
                    && feedback.getResolvedAt() == null) {
                feedback.setResolvedAt(new Date());
            }
            return feedback;
        });
    }
}
