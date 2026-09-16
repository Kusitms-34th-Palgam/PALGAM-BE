package com.palgam.domain.trend;

import lombok.*;

import jakarta.persistence.*;
import com.palgam.domain.common.BusinessDivision;
import java.time.Instant;
import java.time.LocalDate;

import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** 전체 또는 사업부 범위로 제공되는 주간 요약. */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "weekly_insight")
@EntityListeners(AuditingEntityListener.class)
public class WeeklyInsight {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "business_division", length = 30)
    private BusinessDivision businessDivision;

    @Column(name = "week_start", nullable = false)
    private LocalDate weekStart;

    @Column(name = "content", columnDefinition = "text", nullable = false)
    private String content;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public WeeklyInsight(BusinessDivision businessDivision, LocalDate weekStart, String content) {
        this.businessDivision = businessDivision;
        this.weekStart = weekStart;
        this.content = content;
    }
}
