package com.parking_service.parking_service.account;

import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic filter specifications for unified account directory queries.
 */
public final class AccountSpecifications {

    private AccountSpecifications() {
    }

    public static Specification<Account> withFilter(
            AccountType accountType,
            String status,
            Boolean profileCompleted,
            String queryText,
            LocalDateTime startDate,
            LocalDateTime endExclusive) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (accountType != null) {
                predicates.add(cb.equal(root.get("accountType"), accountType));
            }
            if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status.trim())) {
                predicates.add(cb.equal(cb.upper(root.get("status")), status.trim().toUpperCase(Locale.ROOT)));
            }
            if (profileCompleted != null) {
                predicates.add(cb.equal(root.get("profileCompleted"), profileCompleted));
            }
            if (queryText != null && !queryText.trim().isEmpty()) {
                String pattern = "%" + escapeLike(queryText.trim().toLowerCase(Locale.ROOT)) + "%";
                Expression<String> nameExpr = cb.lower(cb.coalesce(root.get("name"), cb.literal("")));
                Expression<String> emailExpr = cb.lower(cb.coalesce(root.get("email"), cb.literal("")));
                Expression<String> businessExpr = cb.lower(cb.coalesce(root.get("businessName"), cb.literal("")));
                predicates.add(cb.or(
                        cb.like(nameExpr, pattern, '\\'),
                        cb.like(emailExpr, pattern, '\\'),
                        cb.like(businessExpr, pattern, '\\')));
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

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
