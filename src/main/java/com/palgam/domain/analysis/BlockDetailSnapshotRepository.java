package com.palgam.domain.analysis;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockDetailSnapshotRepository extends JpaRepository<BlockDetailSnapshot, Long> {
    Optional<BlockDetailSnapshot> findFirstByBlockIdOrderByVersionDesc(Long blockId);
}
