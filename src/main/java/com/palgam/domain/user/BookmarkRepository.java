package com.palgam.domain.user;

import com.palgam.domain.collection.Block;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookmarkRepository extends JpaRepository<Bookmark, Long> {

    @Query("""
            select bm.block.id from Bookmark bm
            where bm.user.id = :userId and bm.block.id in :blockIds
            """)
    List<Long> findBookmarkedBlockIds(@Param("userId") Long userId,
                                      @Param("blockIds") Collection<Long> blockIds);

    boolean existsByUserIdAndBlockId(Long userId, Long blockId);

    void deleteByUserIdAndBlockId(Long userId, Long blockId);

    /**
     * DB의 {@code uq_bookmark_user_block}에 기대 원자적으로 등록한다. exists-확인 후 save로
     * 나누면 동시 등록 요청 사이에 경쟁이 생겨 한쪽이 unique 제약 위반으로 실패할 수 있다
     * ({@code RecentBlockViewRepository.upsertViewedAt}과 같은 이유로 같은 패턴을 쓴다).
     *
     * <p>{@code now()} 대신 {@code clock_timestamp()}를 쓴다. {@code now()}는 트랜잭션
     * 시작 시각에 고정돼 같은 트랜잭션 안에서 여러 번 등록해도 같은 값이 찍힌다 —
     * 정렬(최근 등록 순)이 무의미해진다.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            insert into bookmark (user_id, block_id, created_at)
            values (:userId, :blockId, clock_timestamp())
            on conflict (user_id, block_id) do nothing
            """, nativeQuery = true)
    void insertIgnoringConflict(@Param("userId") Long userId, @Param("blockId") Long blockId);

    /**
     * 사용자가 북마크한 Block 중 title·summary·keywords 어디든 keyword가 부분일치하는 것.
     * {@code keyword}가 비어 있으면 전체를 반환한다. 북마크한 순서(최신 우선)로 정렬하고,
     * 같은 시각이면 {@code id} 내림차순으로 고정해 순서가 흔들리지 않게 한다.
     */
    @Query(value = """
            select b.* from block b
            join bookmark bm on bm.block_id = b.id
            where bm.user_id = :userId
              and (:keyword is null or :keyword = '' or
                   b.title ilike concat('%', :keyword, '%') or
                   b.summary ilike concat('%', :keyword, '%') or
                   exists (
                       select 1 from jsonb_array_elements_text(b.keywords) kw
                       where kw ilike concat('%', :keyword, '%')
                   ))
            order by bm.created_at desc, bm.id desc
            """, nativeQuery = true)
    List<Block> searchBookmarkedBlocks(@Param("userId") Long userId, @Param("keyword") String keyword);
}
