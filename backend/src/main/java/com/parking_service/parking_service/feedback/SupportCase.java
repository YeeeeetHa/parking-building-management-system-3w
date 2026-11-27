package com.parking_service.parking_service.feedback;

import com.parking_service.parking_service.account.Account;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Authenticated customer feedback entry mapped to {@code support_case}.
 */
@Entity
@Table(name = "support_case")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class SupportCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "case_id", nullable = false)
    private Integer caseId;

    @Builder.Default
    @Column(name = "case_category", nullable = false, length = 10)
    private String caseCategory = "FEEDBACK";

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", referencedColumnName = "account_id", nullable = false)
    private Account account;

    @Column(name = "case_type", nullable = false, length = 40)
    private String caseType;

    @Column(name = "content", nullable = false, length = 2000)
    private String content;

    @Builder.Default
    @Column(name = "priority", nullable = false, length = 10)
    private String priority = "MEDIUM";

    @Builder.Default
    @Column(name = "status", nullable = false, length = 15)
    private String status = "OPEN";

    @Column(name = "staff_note", length = 500)
    private String staffNote;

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

    @Builder.Default
    @OneToMany(mappedBy = "supportCase", cascade = CascadeType.ALL)
    private List<CaseAttachment> attachments = new ArrayList<>();

    public String getCustomerDisplayName() {
        return account != null ? account.getName() : "";
    }

    public String getCustomerDisplayEmail() {
        return account != null ? account.getEmail() : "";
    }
}
