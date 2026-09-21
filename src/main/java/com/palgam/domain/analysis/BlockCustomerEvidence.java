package com.palgam.domain.analysis;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_customer_evidence")
public class BlockCustomerEvidence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private BlockDetailSnapshot snapshot;

    @Column(name = "display_order", nullable = false)
    private Integer displayOrder;

    @Column(length = 500, nullable = false)
    private String title;

    @Column(name = "evidence_date")
    private LocalDate date;

    @Column(columnDefinition = "text", nullable = false)
    private String summary;

    @Column(columnDefinition = "text", nullable = false)
    private String url;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", length = 30)
    private CustomerEvidenceSourceType sourceType;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_role", length = 20)
    private CustomerEvidenceSourceRole sourceRole;

    @Column(length = 100)
    private String channel;

    @Column(name = "canonical_key", length = 500)
    private String canonicalKey;

    @Column(name = "duplicate_of_canonical_key", length = 500)
    private String duplicateOfCanonicalKey;
}
