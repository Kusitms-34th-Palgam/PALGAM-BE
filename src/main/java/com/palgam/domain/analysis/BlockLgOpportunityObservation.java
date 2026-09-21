package com.palgam.domain.analysis;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** V11에서 AI가 확정한 LG·경쟁사 관측 원문 메타데이터다. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_lg_opportunity_observation")
public class BlockLgOpportunityObservation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private BlockDetailSnapshot snapshot;

    @Column(name = "observation_id", length = 200, nullable = false)
    private String observationId;

    @Column(name = "capability_taxonomy", length = 200, nullable = false)
    private String capabilityTaxonomy;

    @Column(length = 200, nullable = false)
    private String company;

    @Column(name = "subject_kind", length = 20, nullable = false)
    private String subjectKind;

    @Column(length = 500, nullable = false)
    private String name;

    @Column(name = "observation_status", length = 20, nullable = false)
    private String observationStatus;

    @Column(name = "capability_match")
    private Boolean capabilityMatch;

    @Column(columnDefinition = "text", nullable = false)
    private String url;

    @Column(name = "retrieved_at", nullable = false)
    private Instant retrievedAt;

    @Column(name = "document_sha256", length = 64, nullable = false)
    private String documentSha256;

    @Column(name = "review_version", length = 100, nullable = false)
    private String reviewVersion;

    @Column(columnDefinition = "text", nullable = false)
    private String quote;

    @Column(name = "source_role", length = 20, nullable = false)
    private String sourceRole;
}
