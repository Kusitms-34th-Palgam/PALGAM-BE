package com.palgam.domain.user;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    @Query("""
            select new com.palgam.domain.user.BlockCommentCount(c.block.id, count(c))
            from Comment c
            where c.block.id in :blockIds
            group by c.block.id
            """)
    List<BlockCommentCount> countByBlockIds(@Param("blockIds") Collection<Long> blockIds);

    long countByBlockId(Long blockId);
}
