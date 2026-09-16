package com.palgam.application.block;

import com.fasterxml.jackson.databind.JsonNode;
import com.palgam.api.block.dto.AxisAssessmentResponse;
import com.palgam.api.block.dto.BlockAnalysisResponse;
import com.palgam.api.block.dto.BlockCommentsResponse;
import com.palgam.api.block.dto.BlockDetailResponse;
import com.palgam.api.block.dto.BlockListResponse;
import com.palgam.api.block.dto.BlockCountsResponse;
import com.palgam.api.block.dto.BlockSummaryResponse;
import com.palgam.api.block.dto.MegaTrendResponse;
import com.palgam.domain.analysis.BlockAnalysis;
import com.palgam.domain.analysis.BlockAnalysisRepository;
import com.palgam.domain.analysis.BlockAxisAssessmentRepository;
import com.palgam.domain.analysis.AxisType;
import com.palgam.domain.analysis.ScoreStatus;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockMegaTrend;
import com.palgam.domain.collection.BlockMegaTrendRepository;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.collection.BlockRelationTypeCount;
import com.palgam.domain.collection.RelationType;
import com.palgam.domain.user.BlockCommentCount;
import com.palgam.domain.user.BookmarkRepository;
import com.palgam.domain.user.CommentRepository;
import com.palgam.domain.user.RecentBlockViewRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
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
 * <p>Block마다 최신 {@code version} 분석 한 건만 화면에 쓴다. 분석·메가 트렌드·북마크·댓글 수는
 * 행마다 조회하지 않고 페이지 전체의 ID로 한 번씩 모아 조회한다.
 */
@Service
@Transactional(readOnly = true)
public class BlockQueryService {

    /** 연관성 미분류 Block을 세는 집계 키. {@code relation_type}에 저장되는 값이 아니다. */
    private static final String UNCLASSIFIED = "UNCLASSIFIED";

    private final BlockRepository blockRepository;
    private final BlockAnalysisRepository blockAnalysisRepository;
    private final BlockAxisAssessmentRepository blockAxisAssessmentRepository;
    private final BlockMegaTrendRepository blockMegaTrendRepository;
    private final BookmarkRepository bookmarkRepository;
    private final CommentRepository commentRepository;
    private final RecentBlockViewRepository recentBlockViewRepository;
    private final AssessmentNoticeFactory assessmentNoticeFactory;

    public BlockQueryService(BlockRepository blockRepository,
                             BlockAnalysisRepository blockAnalysisRepository,
                             BlockAxisAssessmentRepository blockAxisAssessmentRepository,
                             BlockMegaTrendRepository blockMegaTrendRepository,
                             BookmarkRepository bookmarkRepository,
                             CommentRepository commentRepository,
                             RecentBlockViewRepository recentBlockViewRepository,
                             AssessmentNoticeFactory assessmentNoticeFactory) {
        this.blockRepository = blockRepository;
        this.blockAnalysisRepository = blockAnalysisRepository;
        this.blockAxisAssessmentRepository = blockAxisAssessmentRepository;
        this.blockMegaTrendRepository = blockMegaTrendRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.commentRepository = commentRepository;
        this.recentBlockViewRepository = recentBlockViewRepository;
        this.assessmentNoticeFactory = assessmentNoticeFactory;
    }

    public BlockListResponse findBlocks(Long userId, int page, int size) {
        Page<Block> blocks = blockRepository.findAllOrderByLatestOverallScoreDesc(PageRequest.of(page, size));
        List<Long> blockIds = blocks.getContent().stream().map(Block::getId).toList();

        Map<Long, BlockAnalysis> latestAnalyses = latestAnalysesByBlockId(blockIds);
        Map<Long, List<MegaTrendResponse>> megaTrends = megaTrendsByBlockId(blockIds);
        Set<Long> bookmarkedBlockIds = bookmarkedBlockIds(userId, blockIds);
        Map<Long, Long> commentCounts = commentCountsByBlockId(blockIds);

        List<BlockSummaryResponse> items = blocks.getContent().stream()
                .map(block -> toSummary(
                        block,
                        latestAnalyses.get(block.getId()),
                        megaTrends.getOrDefault(block.getId(), List.of()),
                        bookmarkedBlockIds.contains(block.getId()),
                        commentCounts.getOrDefault(block.getId(), 0L)))
                .toList();

        return new BlockListResponse(
                items,
                blocks.getTotalElements(),
                page,
                size,
                assessmentNoticeFactory.create());
    }

    /**
     * 연관성 유형별 Block 수.
     *
     * <p>0건인 유형도 생략하지 않는다. 배지에서 키가 사라지면 "0건"과 "집계 대상 아님"이
     * 구분되지 않는다. {@code relationType}이 {@code null}인 Block은 4개 유형 어디에도
     * 넣지 않고 {@code UNCLASSIFIED}로만 센다.
     */
    public BlockCountsResponse countByRelationType() {
        Map<RelationType, Long> counted = new HashMap<>();
        long unclassified = 0;

        for (BlockRelationTypeCount row : blockRepository.countGroupByRelationType()) {
            if (row.relationType() == null) {
                unclassified += row.count();
            } else {
                counted.merge(row.relationType(), row.count(), Long::sum);
            }
        }

        List<BlockCountsResponse.RelationTypeCount> counts = new ArrayList<>();
        long total = 0;
        for (RelationType relationType : RelationType.values()) {
            long count = counted.getOrDefault(relationType, 0L);
            counts.add(new BlockCountsResponse.RelationTypeCount(relationType.name(), count));
            total += count;
        }
        counts.add(new BlockCountsResponse.RelationTypeCount(UNCLASSIFIED, unclassified));
        total += unclassified;

        return new BlockCountsResponse(total, counts);
    }

    /**
     * Block 상세.
     *
     * <p>분석이나 댓글이 없어도 오류가 아니다. 없음은 {@code null}과 빈 배열로 구분한다.
     */
    @Transactional
    public BlockDetailResponse findBlock(Long userId, Long blockId) {
        Block block = blockRepository.findById(blockId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BLOCK_NOT_FOUND, Map.of("blockId", blockId)));

        recentBlockViewRepository.upsertViewedAt(userId, blockId, Instant.now());

        BlockAnalysis analysis = blockAnalysisRepository.findLatestByBlockId(blockId).orElse(null);
        BigDecimal overallScore = analysis == null ? null : analysis.getOverallScore();
        BigDecimal coverage = analysis == null ? null : analysis.getCoverage();
        long commentCount = commentRepository.countByBlockId(blockId);

        return new BlockDetailResponse(
                block.getId(),
                block.getTitle(),
                block.getSummary(),
                block.getBusinessDivision(),
                megaTrendsByBlockId(List.of(blockId)).getOrDefault(blockId, List.of()),
                block.getRelationType(),
                toKeywords(block.getKeywords()),
                overallScore,
                coverage,
                ScoreStatus.of(overallScore, coverage),
                userId != null && bookmarkRepository.existsByUserIdAndBlockId(userId, blockId),
                commentCount,
                toAnalysisResponse(analysis),
                BlockCommentsResponse.countOnly(commentCount));
    }

    private BlockAnalysisResponse toAnalysisResponse(BlockAnalysis analysis) {
        if (analysis == null) {
            return null;
        }
        Map<AxisType, AxisAssessmentResponse> assessedAxes = blockAxisAssessmentRepository
                .findByBlockAnalysisIdOrderByAxisAsc(analysis.getId()).stream()
                .collect(Collectors.toMap(
                        assessment -> assessment.getAxis(),
                        AxisAssessmentResponse::from,
                        (left, right) -> left,
                        () -> new EnumMap<>(AxisType.class)));
        List<AxisAssessmentResponse> axes = java.util.Arrays.stream(AxisType.values())
                .map(axis -> assessedAxes.getOrDefault(axis, AxisAssessmentResponse.unassessed(axis)))
                .toList();

        return new BlockAnalysisResponse(
                analysis.getId(),
                analysis.getVersion(),
                analysis.getAnalyzedAt(),
                analysis.getOverallScore(),
                analysis.getCoverage(),
                ScoreStatus.of(analysis.getOverallScore(), analysis.getCoverage()),
                JsonNodes.toPlainValue(analysis.getLgConnection()),
                axes,
                JsonNodes.toPlainValue(analysis.getWhyTrending()),
                JsonNodes.toPlainValue(analysis.getCompetitorStartup()));
    }

    private BlockSummaryResponse toSummary(Block block,
                                           BlockAnalysis analysis,
                                           List<MegaTrendResponse> megaTrends,
                                           boolean bookmarked,
                                           long commentCount) {
        BigDecimal overallScore = analysis == null ? null : analysis.getOverallScore();
        BigDecimal coverage = analysis == null ? null : analysis.getCoverage();

        return new BlockSummaryResponse(
                block.getId(),
                block.getTitle(),
                block.getSummary(),
                block.getBusinessDivision(),
                megaTrends,
                block.getRelationType(),
                toKeywords(block.getKeywords()),
                overallScore,
                coverage,
                ScoreStatus.of(overallScore, coverage),
                bookmarked,
                commentCount,
                analysis == null ? null : analysis.getAnalyzedAt());
    }

    private Map<Long, BlockAnalysis> latestAnalysesByBlockId(Collection<Long> blockIds) {
        if (blockIds.isEmpty()) {
            return Map.of();
        }
        return blockAnalysisRepository.findLatestByBlockIds(blockIds).stream()
                .collect(Collectors.toMap(analysis -> analysis.getBlock().getId(), Function.identity()));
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
}
