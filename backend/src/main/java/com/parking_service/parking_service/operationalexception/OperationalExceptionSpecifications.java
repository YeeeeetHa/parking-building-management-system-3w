package com.parking_service.parking_service.operationalexception;

import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic filter specifications for operational exception directory queries.
 */
public final class OperationalExceptionSpecifications {

    private OperationalExceptionSpecifications() {
    }

    public static Specification<OperationalException> withFilter(
            String status,
            String exceptionType,
            String category,
            String priority,
            String queryText) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (queryText != null && !queryText.trim().isEmpty()) {
                String raw = queryText.trim();
                String pattern = "%" + escapeLike(raw.toLowerCase(Locale.ROOT)) + "%";
                List<Predicate> search = new ArrayList<>();
                search.add(cb.like(cb.lower(cb.coalesce(root.get("title"), cb.literal(""))), pattern, '\\'));
                search.add(cb.like(cb.lower(cb.coalesce(root.get("description"), cb.literal(""))), pattern, '\\'));
                search.add(cb.like(cb.lower(cb.coalesce(root.get("exceptionType"), cb.literal(""))), pattern, '\\'));
                if (isAllDigits(raw)) {
                    try {
                        search.add(cb.equal(root.get("exceptionId"), Integer.valueOf(raw)));
                    } catch (NumberFormatException ignored) {
                    }
                }
                predicates.add(cb.or(search.toArray(new Predicate[0])));
            }
            addEqualsIgnoreCase(predicates, cb, root.get("status"), status);
            addEqualsIgnoreCase(predicates, cb, root.get("exceptionType"), exceptionType);
            if (category != null && !category.trim().isEmpty()) {
                addEqualsIgnoreCase(predicates, cb, root.get("exceptionCategory"), mapCategory(category));
            }
            addEqualsIgnoreCase(predicates, cb, root.get("priority"), priority);
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static void addEqualsIgnoreCase(
            List<Predicate> predicates,
            jakarta.persistence.criteria.CriteriaBuilder cb,
            jakarta.persistence.criteria.Path<String> path,
            String expected) {
        if (expected != null && !expected.trim().isEmpty()) {
            predicates.add(cb.equal(
                    cb.lower(cb.coalesce(path, cb.literal(""))),
                    expected.trim().toLowerCase(Locale.ROOT)));
        }
    }

    public static String mapCategory(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return "OTHER";
        }
        String norm = raw.trim().toUpperCase(Locale.ROOT);
        if ("PARKING_EDGE".equals(norm) || "DAMAGE".equals(norm) || "OTHER".equals(norm)) {
            return norm;
        }
        return "OTHER";
    }

    private static boolean isAllDigits(String raw) {
        for (int i = 0; i < raw.length(); i++) {
            if (!Character.isDigit(raw.charAt(i))) {
                return false;
            }
        }
        return !raw.isEmpty();
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
