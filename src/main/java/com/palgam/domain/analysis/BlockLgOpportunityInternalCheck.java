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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** V11 내부 검증 결과를 JSONB 대신 정규화해 저장한다. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_lg_opportunity_internal_check")
public class BlockLgOpportunityInternalCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private BlockDetailSnapshot snapshot;

    @Column(name = "check_type", length = 100, nullable = false)
    private String checkType;

    @Column(name = "check_status", length = 30, nullable = false)
    private String checkStatus;

    @Column(columnDefinition = "text")
    private String note;
}
