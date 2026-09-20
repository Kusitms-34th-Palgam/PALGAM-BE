package com.palgam.application.dashboard;

import com.palgam.api.dashboard.dto.DashboardHeatmapResponse;
import com.palgam.api.dashboard.dto.HeatmapCellResponse;
import com.palgam.api.dashboard.dto.HeatmapColumnTotalResponse;
import com.palgam.api.dashboard.dto.HeatmapRowResponse;
import com.palgam.domain.collection.BlockMegaTrendRepository;
import com.palgam.domain.collection.ChannelColumnTotal;
import com.palgam.domain.collection.ChannelRepository;
import com.palgam.domain.collection.HeatmapCellRow;
import com.palgam.domain.collection.MegaTrendRowTotal;
import com.palgam.domain.trend.MegaTrendRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 대시보드 "카테고리×채널 히트맵". 행은 연결된 Block이 가장 많은 MegaTrend 상위 5개,
 * 열은 근거가 가장 많은 Channel 상위 6개다. 집계는 전체 기간 누적이다(기간 필터 없음).
 * {@code docs/specs/dashboard-channel-category-heatmap.md} 참고.
 *
 * <p>행/열 선정(상위 5개/6개)은 채널·메가트렌드 무관 전체 distinct Block 수 기준이지만,
 * 화면에 표시하는 rowTotal/columnTotal은 그 행/열에 실제로 보이는 셀 값들의 **합**이다.
 * 셀 자체는 (megaTrend, channel) 각각 독립적으로 distinct Block 수라, 한 Block이 여러
 * 채널에 근거가 있으면 rowTotal에 그만큼 중복으로 더해질 수 있다 — 의도된 동작이다.
 */
@Service
@Transactional(readOnly = true)
public class DashboardHeatmapService {

    private static final int ROW_COUNT = 5;
    private static final int COLUMN_COUNT = 6;

    private final MegaTrendRepository megaTrendRepository;
    private final ChannelRepository channelRepository;
    private final BlockMegaTrendRepository blockMegaTrendRepository;

    public DashboardHeatmapService(MegaTrendRepository megaTrendRepository,
                                   ChannelRepository channelRepository,
                                   BlockMegaTrendRepository blockMegaTrendRepository) {
        this.megaTrendRepository = megaTrendRepository;
        this.channelRepository = channelRepository;
        this.blockMegaTrendRepository = blockMegaTrendRepository;
    }

    public DashboardHeatmapResponse getHeatmap() {
        List<MegaTrendRowTotal> candidateRows = megaTrendRepository.findTopByConnectedBlockCount(
                PageRequest.ofSize(ROW_COUNT));
        List<ChannelColumnTotal> candidateColumns = channelRepository.findTopByEvidenceBlockCount(
                PageRequest.ofSize(COLUMN_COUNT));

        if (candidateRows.isEmpty() || candidateColumns.isEmpty()) {
            List<HeatmapColumnTotalResponse> columns = candidateColumns.stream()
                    .map(c -> new HeatmapColumnTotalResponse(c.channelName(), 0L))
                    .toList();
            List<HeatmapRowResponse> rows = candidateRows.stream()
                    .map(r -> new HeatmapRowResponse(r.megaTrendName(), List.of(), 0L))
                    .toList();
            return new DashboardHeatmapResponse(rows, columns);
        }

        List<Long> megaTrendIds = candidateRows.stream().map(MegaTrendRowTotal::megaTrendId).toList();
        List<Long> channelIds = candidateColumns.stream().map(ChannelColumnTotal::channelId).toList();

        Map<String, Long> cellCounts = blockMegaTrendRepository.findCellCounts(megaTrendIds, channelIds).stream()
                .collect(Collectors.toMap(
                        cell -> cellKey(cell.megaTrendId(), cell.channelId()), HeatmapCellRow::count));

        List<ChannelColumnTotal> orderedColumns = candidateColumns.stream()
                .map(c -> new ChannelColumnTotal(c.channelId(), c.channelName(), megaTrendIds.stream()
                        .mapToLong(megaTrendId -> cellCounts.getOrDefault(cellKey(megaTrendId, c.channelId()), 0L))
                        .sum()))
                .sorted(Comparator.comparingLong(ChannelColumnTotal::columnTotal).reversed())
                .toList();

        List<HeatmapRowResponse> rows = candidateRows.stream()
                .map(row -> toRow(row, orderedColumns, cellCounts))
                .sorted(Comparator.comparingLong(HeatmapRowResponse::rowTotal).reversed())
                .toList();

        List<HeatmapColumnTotalResponse> columns = orderedColumns.stream()
                .map(c -> new HeatmapColumnTotalResponse(c.channelName(), c.columnTotal()))
                .toList();

        return new DashboardHeatmapResponse(rows, columns);
    }

    private HeatmapRowResponse toRow(MegaTrendRowTotal row, List<ChannelColumnTotal> orderedColumns,
                                     Map<String, Long> cellCounts) {
        List<HeatmapCellResponse> cells = orderedColumns.stream()
                .map(column -> new HeatmapCellResponse(
                        column.channelName(),
                        cellCounts.getOrDefault(cellKey(row.megaTrendId(), column.channelId()), 0L)))
                .toList();
        long rowTotal = cells.stream().mapToLong(HeatmapCellResponse::count).sum();
        return new HeatmapRowResponse(row.megaTrendName(), cells, rowTotal);
    }

    private String cellKey(Long megaTrendId, Long channelId) {
        return megaTrendId + ":" + channelId;
    }
}
