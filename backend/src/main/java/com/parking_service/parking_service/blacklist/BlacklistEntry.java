package com.parking_service.parking_service.blacklist;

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
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Unified blacklist and blacklist-report workflow entry mapped to {@code blacklist_entry}.
 */
@Entity
@Table(name = "blacklist_entry")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class BlacklistEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @Column(name = "blacklist_id", nullable = false)
    private Integer blacklistId;

    @Builder.Default
    @Column(name = "entry_type", nullable = false, length = 15)
    private String entryType = "MANUAL";

    @Builder.Default
    @Column(name = "status", nullable = false, length = 16)
    private String status = "ACTIVE";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "subject_account_id", referencedColumnName = "account_id")
    private Account subjectAccount;

    @Column(name = "subject_name", length = 100)
    private String subjectName;

    @Column(name = "subject_email", length = 100)
    private String subjectEmail;

    @Column(name = "subject_plate", length = 20)
    private String subjectPlate;

    @Column(name = "reason", nullable = false, length = 1000)
    private String reason;

    @Column(name = "evidence_url", length = 500)
    private String evidenceUrl;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reported_by_account_id", referencedColumnName = "account_id", nullable = false)
    private Account reportedByAccount;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_account_id", referencedColumnName = "account_id")
    private Account reviewedByAccount;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "review_note", length = 500)
    private String reviewNote;

    @Builder.Default
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Builder.Default
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
