package com.palgam.domain.analysis;

import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_customer_evidence")
public class BlockCustomerEvidence {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "snapshot_id", nullable = false) private BlockDetailSnapshot snapshot;
    @Column(name = "display_order", nullable = false) private Integer displayOrder;
    @Column(nullable = false, columnDefinition = "text") private String title;
    @Column(name = "evidence_date") private LocalDate evidenceDate;
    @Column(columnDefinition = "text") private String summary;
    @Column(nullable = false, columnDefinition = "text") private String url;
}
