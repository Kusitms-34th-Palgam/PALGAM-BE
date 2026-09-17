package com.palgam.domain.user;

import com.palgam.domain.collection.Block;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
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
     * 사용자가 북마크한 Block 중 title·summary·keywords 어디든 keyword가 부분일치하는 것.
     * {@code keyword}가 비어 있으면 전체를 반환한다. 북마크한 순서(최신 우선)로 정렬한다.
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
            order by bm.created_at desc
            """, nativeQuery = true)
    List<Block> searchBookmarkedBlocks(@Param("userId") Long userId, @Param("keyword") String keyword);
}
