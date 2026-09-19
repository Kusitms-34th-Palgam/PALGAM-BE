package com.palgam.domain.trend;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MegaTrendRepository extends JpaRepository<MegaTrend, Long> {

    List<MegaTrend> findAllByOrderBySortOrderAsc();
}
