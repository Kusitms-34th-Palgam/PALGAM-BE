package com.palgam.application.block;

import com.fasterxml.jackson.databind.JsonNode;
import com.palgam.api.block.dto.BlockListResponse;
import com.palgam.api.block.dto.BlockCountsResponse;
import com.palgam.api.block.dto.BlockSummaryResponse;
import com.palgam.api.block.dto.MegaTrendResponse;
import com.palgam.domain.analysis.BlockDetailSnapshot;
import com.palgam.domain.analysis.BlockDetailSnapshotRepository;
import com.palgam.domain.analysis.BlockDetailStatus;
import com.palgam.domain.analysis.ScoreStatus;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockMegaTrend;
import com.palgam.domain.collection.BlockMegaTrendRepository;
import com.palgam.domain.collection.BlockBusinessDivisionCount;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.BlockCommentCount;
import com.palgam.domain.user.BookmarkRepository;
import com.palgam.domain.user.CommentRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Block 조회. Python 파이프라인이 저장한 결과를 읽기만 하며 수집·분석을 수행하지 않는다.
 *
 * <p>Block마다 최신 {@code version} 상세 스냅샷 한 건만 화면에 쓴다. 상세 조회와 같은 행을
 * 읽으므로 목록과 상세의 표시 점수가 갈라지지 않는다. 스냅샷·메가 트렌드·북마크·댓글 수는
 * 행마다 조회하지 않고 페이지 전체의 ID로 한 번씩 모아 조회한다.
 */
@Service
@Transactional(readOnly = true)
public class BlockQueryService {

    /**
     * 상세 스냅샷에는 {@code coverage} 원시값이 없다. 5축 전체가 확정된 {@code READY} 점수는
     * 곧 완결 점수이므로 스케일을 기존 {@code block_analysis.coverage NUMERIC(3,2)} 응답과
     * 같게 맞춰 {@code 1.00}으로 채운다.
     */
    private static final BigDecimal FULL_COVERAGE = new BigDecimal("1.00");

    private final BlockRepository blockRepository;
    private final BlockDetailSnapshotRepository blockDetailSnapshotRepository;
    private final BlockMegaTrendRepository blockMegaTrendRepository;
    private final BookmarkRepository bookmarkRepository;
    private final CommentRepository commentRepository;

    public BlockQueryService(BlockRepository blockRepository,
                             BlockDetailSnapshotRepository blockDetailSnapshotRepository,
                             BlockMegaTrendRepository blockMegaTrendRepository,
                             BookmarkRepository bookmarkRepository,
                             CommentRepository commentRepository) {
        this.blockRepository = blockRepository;
        this.blockDetailSnapshotRepository = blockDetailSnapshotRepository;
        this.blockMegaTrendRepository = blockMegaTrendRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.commentRepository = commentRepository;
    }

    public BlockListResponse findBlocks(Long userId, int page, int size, String keyword) {
        Page<Block> blocks = blockRepository.findAllOrderByLatestOverallScoreDesc(
                normalizeKeyword(keyword), PageRequest.of(page, size));
        List<Long> blockIds = blocks.getContent().stream().map(Block::getId).toList();

        Map<Long, BlockDetailSnapshot> latestSnapshots = latestSnapshotsByBlockId(blockIds);
        Map<Long, List<MegaTrendResponse>> megaTrends = megaTrendsByBlockId(blockIds);
        Set<Long> bookmarkedBlockIds = bookmarkedBlockIds(userId, blockIds);
        Map<Long, Long> commentCounts = commentCountsByBlockId(blockIds);

        List<BlockSummaryResponse> items = blocks.getContent().stream()
                .map(block -> toSummary(
                        block,
                        latestSnapshots.get(block.getId()),
                        megaTrends.getOrDefault(block.getId(), List.of()),
                        bookmarkedBlockIds.contains(block.getId()),
                        commentCounts.getOrDefault(block.getId(), 0L)))
                .toList();

        return new BlockListResponse(
                items,
                blocks.getTotalElements(),
                page,
                size,
                null);
    }

    /**
     * 사업부별 Block 수.
     *
     * <p>0건인 사업부도 생략하지 않는다. 배지에서 키가 사라지면 "0건"과 "집계 대상 아님"이
     * 구분되지 않는다. {@code businessDivision}은 NOT NULL이므로 미분류 집계 키가 없고
     * {@code counts}의 합은 항상 전체 Block 수와 같다.
     */
    public BlockCountsResponse countByBusinessDivision() {
        Map<BusinessDivision, Long> counted = new HashMap<>();
        for (BlockBusinessDivisionCount row : blockRepository.countGroupByBusinessDivision()) {
            counted.merge(row.businessDivision(), row.count(), Long::sum);
        }

        List<BlockCountsResponse.BusinessDivisionCount> counts = new ArrayList<>();
        long total = 0;
        for (BusinessDivision businessDivision : BusinessDivision.values()) {
            long count = counted.getOrDefault(businessDivision, 0L);
            counts.add(new BlockCountsResponse.BusinessDivisionCount(businessDivision, count));
            total += count;
        }

        return new BlockCountsResponse(total, counts);
    }

    /**
     * 최신 스냅샷의 원시 점수를 그대로 싣는다. Spring은 점수를 재산출하지 않는다.
     *
     * <p>스냅샷에 {@code overallScore}가 존재할 때({@code READY} 완결 점수 또는 {@code PARTIAL} 잠정 점수)
     * 원시 점수를 그대로 싣는다. {@code READY}이면서 점수가 있으면 {@code coverage}를 {@code 1.00}으로 채우고,
     * {@code PARTIAL}이면서 점수가 있으면 {@code coverage}를 {@code null}로 두어
     * {@link ScoreStatus#of}가 {@code PARTIAL}을 고르도록 한다.
     * 점수 미산출 또는 스냅샷 없음은 {@code null}로 내려보낸다.
     */
    private BlockSummaryResponse toSummary(Block block,
                                           BlockDetailSnapshot snapshot,
                                           List<MegaTrendResponse> megaTrends,
                                           boolean bookmarked,
                                           long commentCount) {
        BigDecimal overallScore = snapshot == null ? null : snapshot.getOverallScore();
        BigDecimal coverage = (snapshot != null && snapshot.getStatus() == BlockDetailStatus.READY && overallScore != null)
                ? FULL_COVERAGE
                : null;

        return new BlockSummaryResponse(
                block.getId(),
                block.getTitle(),
                block.getSummary(),
                block.getBusinessDivision(),
                megaTrends,
                toKeywords(block.getKeywords()),
                overallScore,
                coverage,
                ScoreStatus.of(overallScore, coverage),
                bookmarked,
                commentCount,
                snapshot == null ? null : snapshot.getAnalyzedAt());
    }

    private Map<Long, BlockDetailSnapshot> latestSnapshotsByBlockId(Collection<Long> blockIds) {
        if (blockIds.isEmpty()) {
            return Map.of();
        }
        return blockDetailSnapshotRepository.findLatestByBlockIds(blockIds).stream()
                .collect(Collectors.toMap(snapshot -> snapshot.getBlock().getId(), Function.identity()));
    }

    private Map<Long, List<MegaTrendResponse>> megaTrendsByBlockId(Collection<Long> blockIds) {
        if (blockIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<MegaTrendResponse>> grouped = new HashMap<>();
        for (BlockMegaTrend link : blockMegaTrendRepository.findWithMegaTrendByBlockIds(blockIds)) {
            grouped.computeIfAbsent(link.getBlock().getId(), key -> new ArrayList<>())
                    .add(MegaTrendResponse.from(link.getMegaTrend()));
        }
        return grouped;
    }

    private Set<Long> bookmarkedBlockIds(Long userId, Collection<Long> blockIds) {
        if (userId == null || blockIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(bookmarkRepository.findBookmarkedBlockIds(userId, blockIds));
    }

    private Map<Long, Long> commentCountsByBlockId(Collection<Long> blockIds) {
        if (blockIds.isEmpty()) {
            return Map.of();
        }
        return commentRepository.countByBlockIds(blockIds).stream()
                .collect(Collectors.toMap(BlockCommentCount::blockId, BlockCommentCount::count));
    }

    /** {@code keywords}는 JSONB 문자열 배열이다. 배열이 아니면 빈 목록으로 본다. */
    private List<String> toKeywords(JsonNode keywords) {
        return JsonNodes.toStringList(keywords);
    }

    /**
     * null/공백은 빈 문자열로 통일한다 — 리포지토리 쿼리가 빈 문자열이면 필터 없이
     * 전체를 반환하도록 되어 있다(null을 그대로 넘기면 PostgreSQL 파라미터 타입 추론 에러).
     */
    private String normalizeKeyword(String keyword) {
        return (keyword == null || keyword.isBlank()) ? "" : keyword.trim();
    }
}
