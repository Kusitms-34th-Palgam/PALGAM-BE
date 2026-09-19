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

    /**
     * 목록 조회용. Block/User를 함께 읽어와 N+1을 피한다. {@code blockId}가 {@code null}이면
     * 전체를 반환하고, 아니면 그 Block의 댓글만 반환한다. 최신 댓글이 먼저 오게 정렬한다.
     */
    @Query("""
            select c from Comment c
            join fetch c.block b
            join fetch c.user u
            where (:blockId is null or b.id = :blockId)
            order by c.createdAt desc, c.id desc
            """)
    List<Comment> findAllWithBlockAndUser(@Param("blockId") Long blockId);
}
