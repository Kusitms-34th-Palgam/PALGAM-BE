package com.palgam.domain.analysis;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity @Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "block_customer_evidence_axis")
public class BlockCustomerEvidenceAxis {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "snapshot_id", nullable = false) private BlockDetailSnapshot snapshot;
    @Column(name = "display_order", nullable = false) private Short displayOrder;
    @Column(nullable = false) private String name;
    @Column(nullable = false, precision = 5, scale = 2) private BigDecimal score;
    @Column(columnDefinition = "text") private String reason;
    private String tone;
}
