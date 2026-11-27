package com.parking_service.parking_service.audit;

import com.parking_service.parking_service.account.Account;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/**
 * Dynamic filter specifications for audit log directory queries.
 */
public final class AuditLogSpecifications {

    private AuditLogSpecifications() {
    }

    public static Specification<AuditLog> withFilter(
            String actorQuery,
            String action,
            String targetQuery,
            String detailQuery,
            LocalDateTime startDate,
            LocalDateTime endDateExclusive) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (action != null && !action.trim().isEmpty() && !"ALL".equalsIgnoreCase(action.trim())) {
                predicates.add(cb.equal(cb.upper(root.get("action")), action.trim().toUpperCase(Locale.ROOT)));
            }
            if (actorQuery != null && !actorQuery.trim().isEmpty()) {
                String cleanActor = actorQuery.trim().toLowerCase(Locale.ROOT);
                String aq = "%" + cleanActor + "%";
                Join<AuditLog, Account> accountJoin = root.join("account", JoinType.LEFT);
                Predicate nameLike = cb.like(cb.lower(accountJoin.get("name")), aq);
                Predicate emailLike = cb.like(cb.lower(accountJoin.get("email")), aq);
                if ("system".contains(cleanActor)) {
                    predicates.add(cb.or(nameLike, emailLike, cb.isNull(root.get("account"))));
                } else {
                    predicates.add(cb.or(nameLike, emailLike));
                }
            }
            if (targetQuery != null && !targetQuery.trim().isEmpty()) {
                String tq = "%" + targetQuery.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("targetType"), cb.literal(""))), tq),
                        cb.like(cb.lower(cb.coalesce(root.get("targetId"), cb.literal(""))), tq)));
            }
            if (detailQuery != null && !detailQuery.trim().isEmpty()) {
                String dq = "%" + detailQuery.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("detail"), cb.literal(""))), dq));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }
            if (endDateExclusive != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), endDateExclusive));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
