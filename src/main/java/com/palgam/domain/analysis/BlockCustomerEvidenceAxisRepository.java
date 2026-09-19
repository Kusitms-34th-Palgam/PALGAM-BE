package com.palgam.domain.analysis;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
public interface BlockCustomerEvidenceAxisRepository extends JpaRepository<BlockCustomerEvidenceAxis, Long> {
    List<BlockCustomerEvidenceAxis> findBySnapshotIdOrderByDisplayOrderAsc(Long snapshotId);
}
