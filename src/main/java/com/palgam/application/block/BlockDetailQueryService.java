package com.palgam.application.block;

import com.palgam.api.block.dto.BlockDetailResponse;
import com.palgam.api.block.dto.CustomerEvidenceDisplayGroup;
import com.palgam.api.block.dto.GrowthRateChangeUnavailableReason;
import com.palgam.api.block.dto.GrowthTrend;
import com.palgam.domain.analysis.BlockCustomerEvidenceAxisRepository;
import com.palgam.domain.analysis.BlockCustomerEvidence;
import com.palgam.domain.analysis.BlockCustomerEvidenceRepository;
import com.palgam.domain.analysis.BlockDetailSnapshot;
import com.palgam.domain.analysis.BlockDetailSnapshotRepository;
import com.palgam.domain.analysis.BlockDetailStatus;
import com.palgam.domain.analysis.BlockLgOpportunityInternalCheckRepository;
import com.palgam.domain.analysis.BlockLgOpportunityObservationRepository;
import com.palgam.domain.analysis.BlockMarketCitationRepository;
import com.palgam.domain.analysis.BlockMarketSeriesRepository;
import com.palgam.domain.analysis.CustomerEvidenceSourceRole;
import com.palgam.domain.analysis.CustomerEvidenceSourceType;
import com.palgam.domain.analysis.MarketScopeType;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.user.BookmarkRepository;
import com.palgam.domain.user.RecentBlockViewRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.time.Instant;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Python이 저장한 최신 상세 스냅샷을 계산 없이 응답 DTO로 조립한다. */
@Service
@Transactional(readOnly = true)
public class BlockDetailQueryService {

    private final BlockRepository blockRepository;
    private final BlockDetailSnapshotRepository snapshotRepository;
    private final BlockCustomerEvidenceAxisRepository axisRepository;
    private final BlockCustomerEvidenceRepository evidenceRepository;
    private final BlockMarketSeriesRepository seriesRepository;
    private final BlockMarketCitationRepository citationRepository;
    private final BlockLgOpportunityObservationRepository opportunityObservationRepository;
    private final BlockLgOpportunityInternalCheckRepository opportunityInternalCheckRepository;
    private final RecentBlockViewRepository recentBlockViewRepository;
    private final BookmarkRepository bookmarkRepository;

    public BlockDetailQueryService(
            BlockRepository blockRepository,
            BlockDetailSnapshotRepository snapshotRepository,
            BlockCustomerEvidenceAxisRepository axisRepository,
            BlockCustomerEvidenceRepository evidenceRepository,
            BlockMarketSeriesRepository seriesRepository,
            BlockMarketCitationRepository citationRepository,
            BlockLgOpportunityObservationRepository opportunityObservationRepository,
            BlockLgOpportunityInternalCheckRepository opportunityInternalCheckRepository,
            RecentBlockViewRepository recentBlockViewRepository,
            BookmarkRepository bookmarkRepository
    ) {
        this.blockRepository = blockRepository;
        this.snapshotRepository = snapshotRepository;
        this.axisRepository = axisRepository;
        this.evidenceRepository = evidenceRepository;
        this.seriesRepository = seriesRepository;
        this.citationRepository = citationRepository;
        this.opportunityObservationRepository = opportunityObservationRepository;
        this.opportunityInternalCheckRepository = opportunityInternalCheckRepository;
        this.recentBlockViewRepository = recentBlockViewRepository;
        this.bookmarkRepository = bookmarkRepository;
    }

    @Transactional
    public BlockDetailResponse findBlock(Long userId, Long blockId) {
        Block block = blockRepository.findById(blockId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BLOCK_NOT_FOUND, Map.of("blockId", blockId)));

        recentBlockViewRepository.upsertViewedAt(userId, blockId, Instant.now());
        boolean bookmarked = userId != null && bookmarkRepository.existsByUserIdAndBlockId(userId, blockId);
        BlockDetailSnapshot snapshot = snapshotRepository.findLatestByBlockId(blockId).orElse(null);
        if (snapshot == null) {
            return new BlockDetailResponse(
                    block.getId(),
                    block.getTitle(),
                    block.getBusinessDivision(),
                    JsonNodes.toStringList(block.getKeywords()),
                    bookmarked,
                    new BlockDetailResponse.Overall(null, BlockDetailStatus.PENDING, null),
                    null,
                    null,
                    null);
        }

        List<BlockDetailResponse.Axis> axes = axisRepository
                .findBySnapshotIdOrderByDisplayOrder(snapshot.getId()).stream()
                .map(axis -> new BlockDetailResponse.Axis(
                        axis.getName(), axis.getScore(), axis.getReason(), axis.getTone()))
                .toList();
        List<BlockCustomerEvidence> evidenceRows = evidenceRepository
                .findBySnapshotIdOrderByDisplayOrder(snapshot.getId());
        List<BlockDetailResponse.Evidence> evidence = evidenceRows.stream()
                .map(item -> new BlockDetailResponse.Evidence(
                        item.getTitle(),
                        item.getDate(),
                        item.getSummary(),
                        item.getUrl(),
                        item.getSourceType(),
                        displayGroup(item.getSourceType())))
                .toList();
        List<BlockDetailResponse.SeriesPoint> series = seriesRepository
                .findBySnapshotIdOrderByDisplayOrder(snapshot.getId()).stream()
                .map(point -> new BlockDetailResponse.SeriesPoint(
                        point.getYear(), point.getValue(), point.getUnit()))
                .toList();
        List<BlockDetailResponse.Citation> citations = citationRepository
                .findBySnapshotIdOrderByDisplayOrder(snapshot.getId()).stream()
                .map(citation -> new BlockDetailResponse.Citation(
                        citation.getCitedFor(),
                        citation.getSourceName(),
                        citation.getSourceUrl(),
                        citation.getCitation(),
                        citation.getCapturedAt()))
                .toList();

        return new BlockDetailResponse(
                block.getId(),
                block.getTitle(),
                block.getBusinessDivision(),
                JsonNodes.toStringList(block.getKeywords()),
                bookmarked,
                new BlockDetailResponse.Overall(
                        snapshot.getOverallScore(), snapshot.getStatus(), overallSummary(snapshot)),
                toCustomerEvidence(snapshot, axes, evidenceRows, evidence),
                toMarket(snapshot, series, citations),
                toLgOpportunity(snapshot));
    }

    private String overallSummary(BlockDetailSnapshot snapshot) {
        return snapshot.getStatus() == BlockDetailStatus.NOT_COMPARABLE
                ? snapshot.getStatusReason()
                : snapshot.getOverallSummary();
    }

    private BlockDetailResponse.CustomerEvidence toCustomerEvidence(
            BlockDetailSnapshot snapshot,
            List<BlockDetailResponse.Axis> axes,
            List<BlockCustomerEvidence> evidenceRows,
            List<BlockDetailResponse.Evidence> evidence
    ) {
        List<String> channels = JsonNodes.toStringList(snapshot.getChannels());
        if (snapshot.getCustomerEvidenceScore() == null
                && axes.isEmpty()
                && channels.isEmpty()
                && evidence.isEmpty()) {
            return null;
        }
        List<BlockDetailResponse.SourceCount> sourceCounts = sourceCounts(evidenceRows);
        long totalEvidenceCount = sourceCounts.stream().mapToLong(BlockDetailResponse.SourceCount::count).sum();
        return new BlockDetailResponse.CustomerEvidence(
                snapshot.getCustomerEvidenceScore(), axes, channels, sourceCounts, totalEvidenceCount, evidence);
    }

    private List<BlockDetailResponse.SourceCount> sourceCounts(List<BlockCustomerEvidence> evidenceRows) {
        Map<String, BlockCustomerEvidence> independentEvidence = new LinkedHashMap<>();
        evidenceRows.stream()
                .filter(item -> item.getSourceRole() == CustomerEvidenceSourceRole.THIRD_PARTY)
                .filter(item -> item.getCanonicalKey() != null)
                .forEach(item -> independentEvidence.putIfAbsent(item.getCanonicalKey(), item));

        Map<CustomerEvidenceDisplayGroup, Map<CustomerEvidenceSourceType, Long>> counts =
                new EnumMap<>(CustomerEvidenceDisplayGroup.class);
        for (BlockCustomerEvidence item : independentEvidence.values()) {
            CustomerEvidenceDisplayGroup group = displayGroup(item.getSourceType());
            counts.computeIfAbsent(group, ignored -> new EnumMap<>(CustomerEvidenceSourceType.class))
                    .merge(item.getSourceType(), 1L, Long::sum);
        }

        return List.of(CustomerEvidenceDisplayGroup.values()).stream()
                .map(group -> {
                    Map<CustomerEvidenceSourceType, Long> typeCounts = counts.getOrDefault(group, Map.of());
                    List<BlockDetailResponse.SourceTypeCount> sourceTypes = typeCounts.entrySet().stream()
                            .sorted(Map.Entry.comparingByKey(Comparator.comparingInt(Enum::ordinal)))
                            .map(entry -> new BlockDetailResponse.SourceTypeCount(entry.getKey(), entry.getValue()))
                            .toList();
                    long count = sourceTypes.stream().mapToLong(BlockDetailResponse.SourceTypeCount::count).sum();
                    return new BlockDetailResponse.SourceCount(group, group.label(), count, sourceTypes);
                })
                .toList();
    }

    private CustomerEvidenceDisplayGroup displayGroup(CustomerEvidenceSourceType sourceType) {
        if (sourceType == null) {
            return null;
        }
        return switch (sourceType) {
            case COMMUNITY_POST, QA_POST, BLOG_POST -> CustomerEvidenceDisplayGroup.COMMUNITY;
            case BLOG_REVIEW, MARKETPLACE_REVIEW, VIDEO_REVIEW -> CustomerEvidenceDisplayGroup.USER_REVIEW;
            case NEWS_ARTICLE, OFFICIAL_PRODUCT -> CustomerEvidenceDisplayGroup.PRODUCT_ARTICLE;
            case RESEARCH_PAPER, CODE_REPOSITORY, PATENT -> CustomerEvidenceDisplayGroup.TECHNICAL;
            case MARKET_REPORT -> CustomerEvidenceDisplayGroup.MARKET;
        };
    }

    private BlockDetailResponse.Market toMarket(
            BlockDetailSnapshot snapshot,
            List<BlockDetailResponse.SeriesPoint> series,
            List<BlockDetailResponse.Citation> citations
    ) {
        if (snapshot.getMarketName() == null
                && snapshot.getMarketScope() == null
                && snapshot.getMarketScore() == null
                && snapshot.getCurrentSizeYear() == null
                && snapshot.getHistoricalCagr() == null
                && snapshot.getHistoricalCagrNote() == null
                && snapshot.getRecentGrowth() == null
                && snapshot.getForecastCagr() == null
                && snapshot.getMarketSourceName() == null
                && snapshot.getMarketResearchStatus() == null
                && series.isEmpty()) {
            return null;
        }
        BlockDetailResponse.CurrentSize currentSize = snapshot.getCurrentSizeYear() == null
                ? null
                : new BlockDetailResponse.CurrentSize(
                        snapshot.getCurrentSizeYear(),
                        snapshot.getCurrentSizeValue(),
                        snapshot.getCurrentSizeUnit());
        BlockDetailResponse.Source source = snapshot.getMarketSourceName() == null
                ? null
                : new BlockDetailResponse.Source(
                        snapshot.getMarketSourceName(), snapshot.getMarketSourceUrl());
        GrowthRateChange growthRateChange = growthRateChange(snapshot);
        return new BlockDetailResponse.Market(
                snapshot.getMarketScore(),
                snapshot.getMarketName(),
                snapshot.getMarketScope(),
                snapshot.getMarketTaxonomy(),
                snapshot.getMarketMappingLevel(),
                snapshot.getMarketMappingRationale(),
                snapshot.getMarketScopeType(),
                scopeLabel(snapshot.getMarketScopeType()),
                snapshot.getMarketResearchStatus(),
                snapshot.getMarketResearchStatusReason(),
                snapshot.getMarketGeography(),
                snapshot.getMarketCurrency(),
                snapshot.getMarketBaseYear(),
                snapshot.getMarketContextMissingReason(),
                toSize(snapshot.getPreviousSizeYear(), snapshot.getPreviousSizeValue(), snapshot.getPreviousSizeUnit()),
                snapshot.getPreviousSizeMissingReason(),
                currentSize,
                snapshot.getCurrentSizeMissingReason(),
                snapshot.getHistoricalCagr(),
                snapshot.getHistoricalCagrNote(),
                snapshot.getHistoricalCagrPeriodYears(),
                snapshot.getRecentGrowth(),
                snapshot.getRecentGrowthPeriod(),
                snapshot.getRecentGrowthMissingReason(),
                snapshot.getForecastCagr(),
                snapshot.getForecastCagrMissingReason(),
                growthRateChange.value(),
                growthRateChange.trend(),
                growthRateChange.label(),
                growthRateChange.unavailableReason(),
                series,
                source,
                citations);
    }

    private BlockDetailResponse.Size toSize(Integer year, BigDecimal value, String unit) {
        return year == null ? null : new BlockDetailResponse.Size(year, value, unit);
    }

    /** UI 문구는 BE가 소유한다. FE는 enum을 보고 자체 문구를 고르지 않는다. */
    private String scopeLabel(MarketScopeType scopeType) {
        if (scopeType == null) {
            return null;
        }
        return switch (scopeType) {
            case DIRECT -> "일치하는 시장";
            case ADJACENT -> "인접 시장 참고";
            case UNRESOLVED -> "시장 범위 확인 중";
        };
    }

    /**
     * 성장률 변화는 forecastCagr - recentGrowth(%p)다. 시장 점수와 무관한 UI 해석 정책이며
     * 경계값(±1, ±5)을 바꾸려면 blocks-api spec과 이 메서드를 함께 바꾼다.
     */
    private GrowthRateChange growthRateChange(BlockDetailSnapshot snapshot) {
        BigDecimal recentGrowth = snapshot.getRecentGrowth();
        BigDecimal forecastCagr = snapshot.getForecastCagr();
        if (recentGrowth == null && forecastCagr == null) {
            return GrowthRateChange.unavailable(GrowthRateChangeUnavailableReason.RECENT_AND_FORECAST_GROWTH_MISSING);
        }
        if (recentGrowth == null) {
            return GrowthRateChange.unavailable(GrowthRateChangeUnavailableReason.RECENT_GROWTH_MISSING);
        }
        if (forecastCagr == null) {
            return GrowthRateChange.unavailable(GrowthRateChangeUnavailableReason.FORECAST_CAGR_MISSING);
        }
        BigDecimal value = forecastCagr.subtract(recentGrowth).setScale(4, RoundingMode.HALF_UP);
        GrowthTrend trend = value.compareTo(new BigDecimal("5")) >= 0
                ? GrowthTrend.SHARPLY_ACCELERATING
                : value.compareTo(BigDecimal.ONE) >= 0
                        ? GrowthTrend.ACCELERATING
                        : value.compareTo(new BigDecimal("-1")) >= 0
                                ? GrowthTrend.STEADY
                                : value.compareTo(new BigDecimal("-5")) > 0
                                        ? GrowthTrend.DECELERATING
                                        : GrowthTrend.SHARPLY_DECELERATING;
        return new GrowthRateChange(value, trend, growthTrendLabel(trend), null);
    }

    private String growthTrendLabel(GrowthTrend trend) {
        return switch (trend) {
            case SHARPLY_ACCELERATING -> "급가속";
            case ACCELERATING -> "가속";
            case STEADY -> "유지";
            case DECELERATING -> "둔화";
            case SHARPLY_DECELERATING -> "급둔화";
        };
    }

    private record GrowthRateChange(
            BigDecimal value,
            GrowthTrend trend,
            String label,
            GrowthRateChangeUnavailableReason unavailableReason
    ) {
        static GrowthRateChange unavailable(GrowthRateChangeUnavailableReason reason) {
            return new GrowthRateChange(null, null, null, reason);
        }
    }

    private BlockDetailResponse.LgOpportunity toLgOpportunity(BlockDetailSnapshot snapshot) {
        var observations = opportunityObservationRepository
                .findBySnapshotIdOrderBySubjectKindAscNameAscIdAsc(snapshot.getId());
        List<BlockDetailResponse.RelatedItem> relatedProducts = observations.stream()
                .filter(item -> item.getSubjectKind().equals("PRODUCT"))
                .map(item -> new BlockDetailResponse.RelatedItem(
                        item.getName(), item.getObservationStatus(), item.getUrl()))
                .toList();
        List<BlockDetailResponse.RelatedItem> relatedTechnologies = observations.stream()
                .filter(item -> item.getSubjectKind().equals("TECHNOLOGY"))
                .map(item -> new BlockDetailResponse.RelatedItem(
                        item.getName(), item.getObservationStatus(), item.getUrl()))
                .toList();
        List<BlockDetailResponse.InternalCheck> internalChecks = opportunityInternalCheckRepository
                .findBySnapshotIdOrderByCheckTypeAsc(snapshot.getId()).stream()
                .map(item -> new BlockDetailResponse.InternalCheck(
                        item.getCheckType(), item.getCheckStatus(), item.getNote()))
                .toList();
        if (snapshot.getStatus() != BlockDetailStatus.NOT_COMPARABLE
                && snapshot.getJudgment() == null
                && snapshot.getLgOpportunityScore() == null
                && snapshot.getTechnologyFitScore() == null
                && snapshot.getCustomerChannelFitScore() == null
                && snapshot.getPortfolioFitScore() == null
                && snapshot.getBusiness() == null
                && snapshot.getCustomerTask() == null
                && snapshot.getProductGap() == null
                && snapshot.getCompetitorActivity() == null
                && relatedProducts.isEmpty()
                && relatedTechnologies.isEmpty()
                && internalChecks.isEmpty()) {
            return null;
        }
        return new BlockDetailResponse.LgOpportunity(
                snapshot.getLgOpportunityScore(),
                snapshot.getGapStatus(),
                snapshot.getJudgment(),
                snapshot.getTechnologyFitScore(),
                snapshot.getCustomerChannelFitScore(),
                snapshot.getPortfolioFitScore(),
                snapshot.getBusiness(),
                snapshot.getCustomerTask(),
                snapshot.getProductGap(),
                snapshot.getCompetitorActivity(),
                relatedProducts,
                relatedTechnologies,
                internalChecks);
    }
}
