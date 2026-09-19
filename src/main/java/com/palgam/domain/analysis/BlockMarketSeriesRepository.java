package com.palgam.domain.analysis;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BlockMarketSeriesRepository extends JpaRepository<BlockMarketSeries, Long> {
    List<BlockMarketSeries> findBySnapshotIdOrderByDisplayOrderAsc(Long snapshotId);
}
