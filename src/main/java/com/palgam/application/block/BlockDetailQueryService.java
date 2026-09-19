package com.palgam.application.block;

import com.palgam.api.block.dto.BlockDetailResponse;
import com.palgam.domain.analysis.BlockCustomerEvidenceAxisRepository;
import com.palgam.domain.analysis.BlockCustomerEvidenceRepository;
import com.palgam.domain.analysis.BlockDetailSnapshot;
import com.palgam.domain.analysis.BlockDetailSnapshotRepository;
import com.palgam.domain.analysis.BlockDetailStatus;
import com.palgam.domain.analysis.BlockMarketSeriesRepository;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.user.RecentBlockViewRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.time.Instant;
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
    private final RecentBlockViewRepository recentBlockViewRepository;

    public BlockDetailQueryService(
            BlockRepository blockRepository,
            BlockDetailSnapshotRepository snapshotRepository,
            BlockCustomerEvidenceAxisRepository axisRepository,
            BlockCustomerEvidenceRepository evidenceRepository,
            BlockMarketSeriesRepository seriesRepository,
            RecentBlockViewRepository recentBlockViewRepository
    ) {
        this.blockRepository = blockRepository;
        this.snapshotRepository = snapshotRepository;
        this.axisRepository = axisRepository;
        this.evidenceRepository = evidenceRepository;
        this.seriesRepository = seriesRepository;
        this.recentBlockViewRepository = recentBlockViewRepository;
    }

    @Transactional
    public BlockDetailResponse findBlock(Long userId, Long blockId) {
        Block block = blockRepository.findById(blockId)
                .orElseThrow(() -> new BusinessException(ErrorCode.BLOCK_NOT_FOUND, Map.of("blockId", blockId)));

        recentBlockViewRepository.upsertViewedAt(userId, blockId, Instant.now());
        BlockDetailSnapshot snapshot = snapshotRepository.findLatestByBlockId(blockId).orElse(null);
        if (snapshot == null) {
            return new BlockDetailResponse(
                    block.getId(),
                    block.getTitle(),
                    block.getBusinessDivision(),
                    JsonNodes.toStringList(block.getKeywords()),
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
        List<BlockDetailResponse.Evidence> evidence = evidenceRepository
                .findBySnapshotIdOrderByDisplayOrder(snapshot.getId()).stream()
                .map(item -> new BlockDetailResponse.Evidence(
                        item.getTitle(), item.getDate(), item.getSummary(), item.getUrl()))
                .toList();
        List<BlockDetailResponse.SeriesPoint> series = seriesRepository
                .findBySnapshotIdOrderByDisplayOrder(snapshot.getId()).stream()
                .map(point -> new BlockDetailResponse.SeriesPoint(
                        point.getYear(), point.getValue(), point.getUnit()))
                .toList();

        return new BlockDetailResponse(
                block.getId(),
                block.getTitle(),
                block.getBusinessDivision(),
                JsonNodes.toStringList(block.getKeywords()),
                new BlockDetailResponse.Overall(
                        snapshot.getOverallScore(), snapshot.getStatus(), overallSummary(snapshot)),
                toCustomerEvidence(snapshot, axes, evidence),
                toMarket(snapshot, series),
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
            List<BlockDetailResponse.Evidence> evidence
    ) {
        List<String> channels = JsonNodes.toStringList(snapshot.getChannels());
        if (snapshot.getCustomerEvidenceScore() == null
                && axes.isEmpty()
                && channels.isEmpty()
                && evidence.isEmpty()) {
            return null;
        }
        return new BlockDetailResponse.CustomerEvidence(
                snapshot.getCustomerEvidenceScore(), axes, channels, evidence);
    }

    private BlockDetailResponse.Market toMarket(
            BlockDetailSnapshot snapshot,
            List<BlockDetailResponse.SeriesPoint> series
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
        return new BlockDetailResponse.Market(
                snapshot.getMarketScore(),
                snapshot.getMarketName(),
                snapshot.getMarketScope(),
                currentSize,
                snapshot.getHistoricalCagr(),
                snapshot.getHistoricalCagrNote(),
                snapshot.getRecentGrowth(),
                snapshot.getRecentGrowthPeriod(),
                snapshot.getForecastCagr(),
                series,
                source);
    }

    private BlockDetailResponse.LgOpportunity toLgOpportunity(BlockDetailSnapshot snapshot) {
        List<String> relatedProducts = JsonNodes.toStringList(snapshot.getRelatedProducts());
        List<String> relatedTechnologies = JsonNodes.toStringList(snapshot.getRelatedTechnologies());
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
                && relatedTechnologies.isEmpty()) {
            return null;
        }
        return new BlockDetailResponse.LgOpportunity(
                snapshot.getLgOpportunityScore(),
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
                JsonNodes.toPlainValue(snapshot.getInternalChecks()));
    }
}
