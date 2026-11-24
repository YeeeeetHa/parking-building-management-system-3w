package dao;

import dto.OperationalException;
import dto.Staff;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.TypedQuery;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.JoinType;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;

/**
 * JPA controller for {@link OperationalException}.
 */
public class RefundexceptionJpaController extends BaseJpaDao<OperationalException, Integer> {

    public RefundexceptionJpaController(EntityManagerFactory emf) {
        super(emf, OperationalException.class);
    }

    public static class DirectoryFilter {
        public String queryText;
        public String status;
        public String exceptionType;
        public String category;
        public String priority;
    }

    public int countDirectory(DirectoryFilter filter) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Long> cq = cb.createQuery(Long.class);
            Root<OperationalException> root = cq.from(OperationalException.class);
            cq.select(cb.count(root));
            List<Predicate> predicates = directoryPredicates(cb, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            Long count = em.createQuery(cq).getSingleResult();
            return count == null ? 0 : count.intValue();
        });
    }

    public List<OperationalException> findDirectoryPage(DirectoryFilter filter, int firstResult, int maxResults) {
        return withEm(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<OperationalException> cq = cb.createQuery(OperationalException.class);
            Root<OperationalException> root = cq.from(OperationalException.class);
            root.fetch("createdByStaff", JoinType.LEFT);
            root.fetch("handledByStaff", JoinType.LEFT);
            cq.select(root).distinct(true);
            List<Predicate> predicates = directoryPredicates(cb, root, filter);
            if (!predicates.isEmpty()) {
                cq.where(predicates.toArray(new Predicate[0]));
            }
            cq.orderBy(cb.desc(root.get("createdAt")), cb.desc(root.get("exceptionId")));
            TypedQuery<OperationalException> query = em.createQuery(cq).setFirstResult(Math.max(0, firstResult));
            if (maxResults > 0) {
                query.setMaxResults(maxResults);
            }
            return query.getResultList();
        });
    }

    public static DirectoryFilter toFilter(String status, String type,
            String category, String priority, String query) {
        DirectoryFilter filter = new DirectoryFilter();
        if (!blank(status)) filter.status = status.trim();
        if (!blank(type)) filter.exceptionType = type.trim();
        if (!blank(category)) filter.category = category.trim();
        if (!blank(priority)) filter.priority = priority.trim();
        if (!blank(query)) filter.queryText = query.trim();
        return filter;
    }

    private List<Predicate> directoryPredicates(CriteriaBuilder cb, Root<OperationalException> root, DirectoryFilter filter) {
        List<Predicate> predicates = new ArrayList<Predicate>();
        if (filter == null) {
            return predicates;
        }
        if (!blank(filter.queryText)) {
            String raw = filter.queryText.trim();
            String pattern = "%" + escapeLike(raw.toLowerCase(Locale.ROOT)) + "%";
            List<Predicate> search = new ArrayList<Predicate>();
            search.add(cb.like(cb.lower(cb.coalesce(root.<String>get("title"), cb.literal(""))), pattern, '\\'));
            search.add(cb.like(cb.lower(cb.coalesce(root.<String>get("description"), cb.literal(""))), pattern, '\\'));
            search.add(cb.like(cb.lower(cb.coalesce(root.<String>get("exceptionType"), cb.literal(""))), pattern, '\\'));
            if (isAllDigits(raw)) {
                try {
                    search.add(cb.equal(root.get("exceptionId"), Integer.valueOf(raw)));
                } catch (NumberFormatException ignored) {
                }
            }
            predicates.add(cb.or(search.toArray(new Predicate[0])));
        }
        addEqualsIgnoreCase(cb, predicates, root, "status", filter.status);
        addEqualsIgnoreCase(cb, predicates, root, "exceptionType", filter.exceptionType);
        addEqualsIgnoreCase(cb, predicates, root, "exceptionCategory", mapCategory(filter.category));
        addEqualsIgnoreCase(cb, predicates, root, "priority", filter.priority);
        return predicates;
    }

    private static void addEqualsIgnoreCase(CriteriaBuilder cb, List<Predicate> predicates,
            Root<OperationalException> root, String field, String expected) {
        if (!blank(expected)) {
            predicates.add(cb.equal(cb.lower(cb.coalesce(root.<String>get(field), cb.literal(""))),
                    expected.trim().toLowerCase(Locale.ROOT)));
        }
    }

    private static boolean isAllDigits(String raw) {
        for (int i = 0; i < raw.length(); i++) {
            if (!Character.isDigit(raw.charAt(i))) return false;
        }
        return true;
    }

    public OperationalException findById(Integer id) {
        return withEm(em -> {
            List<OperationalException> list = em.createQuery(
                    "SELECT r FROM OperationalException r "
                    + "LEFT JOIN FETCH r.createdByStaff LEFT JOIN FETCH r.handledByStaff "
                    + "WHERE r.exceptionId = ?1",
                    OperationalException.class)
                    .setParameter(1, id)
                    .getResultList();
            return list.isEmpty() ? null : list.get(0);
        });
    }

    public int createOperationalException(OperationalException item) {
        return inTx(em -> {
            Integer id = insertNative(em, item);
            return id != null ? id.intValue() : 0;
        });
    }

    public ActionResult applyAction(int id, String action, String note, Integer handledBy) {
        return inTx(em -> {
            OperationalException current = em.find(OperationalException.class, id);
            if (current == null) {
                em.getTransaction().rollback();
                return ActionResult.notFound();
            }
            String currentStatus = normalizeLower(current.getStatus());
            String nextStatus;
            int retryCount = current.getRetryCount() != null ? current.getRetryCount() : 0;

            if ("approve".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "escalated", "failed")) return conflict(em, currentStatus);
                nextStatus = "APPROVED";
            } else if ("reject".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "escalated", "failed", "on_hold")) return conflict(em, currentStatus);
                nextStatus = "REJECTED";
            } else if ("acknowledge".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "escalated")) return conflict(em, currentStatus);
                nextStatus = "ACKNOWLEDGED";
            } else if ("start".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "manual_required", "on_hold", "escalated", "failed")) return conflict(em, currentStatus);
                nextStatus = "PROCESSING";
            } else if ("hold".equals(action)) {
                if (!oneOf(currentStatus, "acknowledged", "processing", "approved", "escalated")) return conflict(em, currentStatus);
                nextStatus = "ON_HOLD";
            } else if ("escalate".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "manual_required", "processing", "on_hold", "failed")) return conflict(em, currentStatus);
                nextStatus = "ESCALATED";
            } else if ("retry".equals(action)) {
                if (!"failed".equals(currentStatus)) return conflict(em, currentStatus);
                if (retryCount >= 3) {
                    em.getTransaction().rollback();
                    return ActionResult.conflict("Retry limit of 3 has been reached.");
                }
                retryCount++;
                nextStatus = "PROCESSING";
            } else if ("resolve".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required")) return conflict(em, currentStatus);
                nextStatus = "RESOLVED";
            } else if ("fail".equals(action)) {
                if (!oneOf(currentStatus, "processing", "approved", "escalated", "on_hold")) return conflict(em, currentStatus);
                nextStatus = "FAILED";
            } else if ("cancel".equals(action)) {
                if (!oneOf(currentStatus, "pending_review", "acknowledged", "approved", "processing", "on_hold", "escalated", "failed", "manual_required")) return conflict(em, currentStatus);
                nextStatus = "CANCELLED";
            } else if ("reopen".equals(action)) {
                if (!oneOf(currentStatus, "resolved", "rejected", "cancelled")) return conflict(em, currentStatus);
                nextStatus = "PENDING_REVIEW";
            } else {
                em.getTransaction().rollback();
                return ActionResult.invalid("Unsupported exception action.");
            }

            current.setStatus(nextStatus);
            current.setRetryCount(retryCount);
            if (!blank(note)) {
                current.setStaffNote(note.trim());
            }
            current.setHandledByStaff(handledBy != null ? em.find(Staff.class, handledBy) : null);
            current.setUpdatedAt(new Date());
            current.setResolvedAt("RESOLVED".equals(nextStatus) ? new Date() : null);

            return ActionResult.success(nextStatus, retryCount);
        });
    }

    private Integer insertNative(EntityManager em, OperationalException item) {
        Object result = nativeScalar(em,
                "INSERT INTO operational_exception "
                + "(exception_category, exception_type, title, description, "
                + "priority, status, retry_count, staff_note, "
                + "created_by_staff_id, handled_by_staff_id, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, LOCALTIMESTAMP(0), LOCALTIMESTAMP(0)) "
                + "RETURNING exception_id",
                mapCategory(item.getExceptionCategory()),
                blank(item.getExceptionType()) ? "MANUAL_STAFF_REQUEST" : item.getExceptionType().trim(),
                blank(item.getTitle()) ? "Operational exception" : item.getTitle().trim(),
                blank(item.getDescription()) ? null : item.getDescription().trim(),
                mapPriority(item.getPriority()),
                mapStatus(item.getStatus()),
                Math.max(0, item.getRetryCount() != null ? item.getRetryCount() : 0),
                item.getStaffNote(),
                item.getCreatedByStaff() != null ? item.getCreatedByStaff().getStaffId() : null,
                item.getHandledByStaff() != null ? item.getHandledByStaff().getStaffId() : null);
        return toNullableInt(result);
    }

    private static String mapCategory(String raw) {
        if (blank(raw)) return "OTHER";
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if ("PARKING_EDGE".equals(norm) || "DAMAGE".equals(norm) || "OTHER".equals(norm)) {
            return norm;
        }
        return "OTHER";
    }

    private static String mapPriority(String raw) {
        if (blank(raw)) return "MEDIUM";
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if ("LOW".equals(norm) || "MEDIUM".equals(norm) || "HIGH".equals(norm) || "CRITICAL".equals(norm)) {
            return norm;
        }
        return "MEDIUM";
    }

    private static String mapStatus(String raw) {
        if (blank(raw)) return "PENDING_REVIEW";
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if (oneOf(norm, "PENDING_REVIEW", "ACKNOWLEDGED", "APPROVED", "PROCESSING", "ON_HOLD",
                "ESCALATED", "FAILED", "MANUAL_REQUIRED", "RESOLVED", "REJECTED", "CANCELLED")) {
            return norm;
        }
        return "PENDING_REVIEW";
    }

    private static ActionResult conflict(EntityManager em, String status) {
        em.getTransaction().rollback();
        return ActionResult.conflict("Action is not allowed while status is " + status + ".");
    }

    private static boolean oneOf(String value, String... allowed) {
        for (String item : allowed) {
            if (item.equals(value)) return true;
        }
        return false;
    }

    private static String normalizeLower(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }

    public static final class ActionResult {
        public final boolean success;
        public final int httpStatus;
        public final String message;
        public final String status;
        public final int retryCount;

        private ActionResult(boolean success, int httpStatus, String message,
                String status, int retryCount) {
            this.success = success;
            this.httpStatus = httpStatus;
            this.message = message;
            this.status = status;
            this.retryCount = retryCount;
        }

        public static ActionResult success(String status, int retryCount) {
            return new ActionResult(true, 200, "Exception updated.", status, retryCount);
        }

        public static ActionResult notFound() {
            return new ActionResult(false, 404, "Exception not found.", null, 0);
        }

        public static ActionResult invalid(String message) {
            return new ActionResult(false, 400, message, null, 0);
        }

        public static ActionResult conflict(String message) {
            return new ActionResult(false, 409, message, null, 0);
        }
    }
}
