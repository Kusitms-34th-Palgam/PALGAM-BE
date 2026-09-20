package com.palgam.domain.trend;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WeeklyInsightRepository extends JpaRepository<WeeklyInsight, Long> {

    /** 전체 사업부(businessDivision null) 기준 그 주의 요약. */
    Optional<WeeklyInsight> findByBusinessDivisionIsNullAndWeekStart(LocalDate weekStart);
}
