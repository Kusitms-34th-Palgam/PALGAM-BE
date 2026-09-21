package com.palgam.domain.analysis;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockLgOpportunityObservationRepository extends JpaRepository<BlockLgOpportunityObservation, Long> {

    List<BlockLgOpportunityObservation> findBySnapshotIdOrderBySubjectKindAscNameAscIdAsc(Long snapshotId);
}
