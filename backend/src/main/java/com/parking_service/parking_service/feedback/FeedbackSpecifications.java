package com.parking_service.parking_service.feedback;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic filter specifications for feedback directory queries.
 */
public final class FeedbackSpecifications {

    private FeedbackSpecifications() {
    }

    public static Specification<SupportCase> withFilter(
            String status,
            String type,
            LocalDateTime startDate,
            LocalDateTime endExclusive) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(cb.upper(root.get("caseCategory")), "FEEDBACK"));

            List<String> aliases = statusAliases(status);
            if (!aliases.isEmpty()) {
                Expression<String> statusExpr = cb.upper(cb.coalesce(root.get("status"), cb.literal("")));
                predicates.add(statusExpr.in(aliases));
            }
            if (type != null && !type.trim().isEmpty()) {
                String pattern = "%" + escapeLike(type.trim().toLowerCase(Locale.ROOT)) + "%";
                Expression<String> typeExpr = cb.lower(cb.coalesce(root.get("caseType"), cb.literal("")));
                predicates.add(cb.like(typeExpr, pattern, '\\'));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }
            if (endExclusive != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), endExclusive));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static List<String> statusAliases(String status) {
        if (status == null) {
            return List.of();
        }
        String target = status.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        if (target.isEmpty() || "ALL".equals(target)) {
            return List.of();
        }
        Set<String> aliases = new LinkedHashSet<>();
        aliases.add(target);
        if ("OPEN".equals(target) || "PENDING".equals(target) || "NEW".equals(target)) {
            aliases.add("OPEN");
        } else if ("PROCESSING".equals(target) || "IN_PROGRESS".equals(target)) {
            aliases.add("IN_PROGRESS");
        } else if ("CONFIRMED".equals(target) || "RESOLVED".equals(target) || "COMPLETED".equals(target)) {
            aliases.addAll(Arrays.asList("RESOLVED", "CLOSED"));
        }
        return new ArrayList<>(aliases);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
