package com.palgam.domain.collection;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BlockRepository extends JpaRepository<Block, Long> {

    /**
     * 정렬 기준은 아직 확정되지 않았다(docs/specs/blocks-api.md "확정 필요").
     * 다만 페이지가 겹치거나 빠지지 않으려면 결정적 순서가 필요하므로 {@code id} 내림차순을 쓴다.
     */
    Page<Block> findAllByOrderByIdDesc(Pageable pageable);
}
