package com.palgam.domain.user;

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
}
