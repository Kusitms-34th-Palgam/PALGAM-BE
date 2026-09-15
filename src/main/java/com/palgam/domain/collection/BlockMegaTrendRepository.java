package com.palgam.domain.collection;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BlockMegaTrendRepository extends JpaRepository<BlockMegaTrend, Long> {

    @Query("""
            select bmt from BlockMegaTrend bmt
            join fetch bmt.megaTrend
            where bmt.block.id in :blockIds
            order by bmt.displayOrder asc
            """)
    List<BlockMegaTrend> findWithMegaTrendByBlockIds(@Param("blockIds") Collection<Long> blockIds);
}
