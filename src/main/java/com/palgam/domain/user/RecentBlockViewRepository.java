package com.palgam.domain.user;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecentBlockViewRepository extends JpaRepository<RecentBlockView, Long> {

    Optional<RecentBlockView> findByUserIdAndBlockId(Long userId, Long blockId);

    long countByUserIdAndBlockId(Long userId, Long blockId);

    /** 사용자가 마지막으로 연 Block 최신 20개. {@code docs/specs/user-recent-signals.md} 참고. */
    List<RecentBlockView> findTop20ByUserIdOrderByViewedAtDesc(Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into recent_block_view (user_id, block_id, viewed_at)
            values (:userId, :blockId, :viewedAt)
            on conflict (user_id, block_id)
            do update set viewed_at = excluded.viewed_at
            """, nativeQuery = true)
    void upsertViewedAt(@Param("userId") Long userId,
                        @Param("blockId") Long blockId,
                        @Param("viewedAt") Instant viewedAt);
}
