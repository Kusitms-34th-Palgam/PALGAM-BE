package com.palgam.domain.analysis;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockLgOpportunityInternalCheckRepository extends JpaRepository<BlockLgOpportunityInternalCheck, Long> {

    List<BlockLgOpportunityInternalCheck> findBySnapshotIdOrderByCheckTypeAsc(Long snapshotId);
}
