package com.palgam.domain.analysis;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockCustomerEvidenceRepository extends JpaRepository<BlockCustomerEvidence, Long> {
    List<BlockCustomerEvidence> findBySnapshotIdOrderByDisplayOrder(Long snapshotId);
}
