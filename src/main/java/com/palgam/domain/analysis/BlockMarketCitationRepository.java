package com.palgam.domain.analysis;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockMarketCitationRepository extends JpaRepository<BlockMarketCitation, Long> {
    List<BlockMarketCitation> findBySnapshotIdOrderByDisplayOrder(Long snapshotId);
}
