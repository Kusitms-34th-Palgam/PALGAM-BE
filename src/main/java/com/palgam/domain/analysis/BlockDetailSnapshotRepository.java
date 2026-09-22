package com.palgam.domain.analysis;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlockDetailSnapshotRepository extends JpaRepository<BlockDetailSnapshot, Long> {

    @Query("""
            select snapshot from BlockDetailSnapshot snapshot
            where snapshot.block.id in :blockIds
              and snapshot.version = (
                  select max(latest.version) from BlockDetailSnapshot latest
                  where latest.block.id = snapshot.block.id
              )
              and snapshot.id = (
                  select max(latestById.id) from BlockDetailSnapshot latestById
                  where latestById.block.id = snapshot.block.id
                    and latestById.version = snapshot.version
              )
            """)
    List<BlockDetailSnapshot> findLatestByBlockIds(@Param("blockIds") Collection<Long> blockIds);

    @Query("""
            select snapshot from BlockDetailSnapshot snapshot
            where snapshot.block.id = :blockId
              and snapshot.version = (
                  select max(latest.version) from BlockDetailSnapshot latest
                  where latest.block.id = :blockId
              )
              and snapshot.id = (
                  select max(latestById.id) from BlockDetailSnapshot latestById
                  where latestById.block.id = :blockId
                    and latestById.version = snapshot.version
              )
            """)
    Optional<BlockDetailSnapshot> findLatestByBlockId(@Param("blockId") Long blockId);
}
