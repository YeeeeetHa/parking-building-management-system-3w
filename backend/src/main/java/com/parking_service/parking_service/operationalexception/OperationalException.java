package com.parking_service.parking_service.operationalexception;

import com.parking_service.parking_service.account.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Operational exception workflow entity mapped to {@code operational_exception}.
 */
@Entity
@Table(name = "operational_exception")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class OperationalException {

    private static final Pattern CUSTOMER_NAME_PATTERN =
            Pattern.compile("^(?i)Customer\\s+(.+?)\\s+\\(ID:");
    private static final Pattern CUSTOMER_EMAIL_PATTERN =
            Pattern.compile("(?i)\\bemail:\\s*([^\\s,)]+@[^\\s,)]+)");
    private static final Pattern PLATE_PATTERN =
            Pattern.compile("(?i)\\bplate\\s+([A-Z0-9._-]+)");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "exception_id", nullable = false)
    private Integer exceptionId;

    @Builder.Default
    @Column(name = "exception_category", nullable = false, length = 20)
    private String exceptionCategory = "OTHER";

    @Column(name = "exception_type", nullable = false, length = 40)
    private String exceptionType;

    @Column(name = "title", length = 150)
    private String title;

    @Column(name = "description", length = 1000)
    private String description;

    @Builder.Default
    @Column(name = "priority", nullable = false, length = 10)
    private String priority = "MEDIUM";

    @Builder.Default
    @Column(name = "status", nullable = false, length = 20)
    private String status = "PENDING_REVIEW";

    @Builder.Default
    @JdbcTypeCode(SqlTypes.SMALLINT)
    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @Column(name = "staff_note", length = 500)
    private String staffNote;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_account_id", referencedColumnName = "account_id")
    private Account createdByAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "handled_by_account_id", referencedColumnName = "account_id")
    private Account handledByAccount;

    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    public String deriveCustomerName() {
        return extractFromDescription(CUSTOMER_NAME_PATTERN);
    }

    public String deriveCustomerEmail() {
        return extractFromDescription(CUSTOMER_EMAIL_PATTERN);
    }

    public String deriveLicensePlate() {
        if (title != null && title.contains(": ")) {
            String candidate = title.substring(title.lastIndexOf(": ") + 2).trim();
            if (!candidate.isEmpty()) {
                return candidate;
            }
        }
        return extractFromDescription(PLATE_PATTERN);
    }

    private String extractFromDescription(Pattern pattern) {
        if (description == null || description.isEmpty()) {
            return null;
        }
        Matcher matcher = pattern.matcher(description);
        return matcher.find() ? matcher.group(1).trim() : null;
    }
}
