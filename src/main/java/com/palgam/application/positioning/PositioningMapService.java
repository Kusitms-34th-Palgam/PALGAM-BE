package com.palgam.application.positioning;

import com.palgam.api.positioning.dto.PositioningCoordinateStatus;
import com.palgam.api.positioning.dto.PositioningMapCreateResponse;
import com.palgam.api.positioning.dto.PositioningMapDetailResponse;
import com.palgam.api.positioning.dto.PositioningMapListResponse;
import com.palgam.api.positioning.dto.PositioningMapPreviewBlockResponse;
import com.palgam.api.positioning.dto.PositioningMapPreviewResponse;
import com.palgam.api.positioning.dto.PositioningMapRenameResponse;
import com.palgam.api.positioning.dto.PositioningMapSavedBlockResponse;
import com.palgam.api.positioning.dto.PositioningMapSummaryResponse;
import com.palgam.application.block.JsonNodes;
import com.palgam.domain.analysis.BlockAnalysis;
import com.palgam.domain.analysis.BlockAnalysisRepository;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.positioning.CompetitivePositioningCoordinate;
import com.palgam.domain.positioning.CompetitivePositioningCoordinateRepository;
import com.palgam.domain.positioning.CompetitivePositioningRun;
import com.palgam.domain.positioning.CompetitivePositioningRunRepository;
import com.palgam.domain.positioning.CoordinateStatus;
import com.palgam.domain.user.PositioningMap;
import com.palgam.domain.user.PositioningMapBlock;
import com.palgam.domain.user.PositioningMapBlockCount;
import com.palgam.domain.user.PositioningMapBlockRepository;
import com.palgam.domain.user.PositioningMapRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 포지셔닝 맵 미리보기와 저장 맵 관리.
 *
 * <p>좌표는 Python 파이프라인이 산출·적재한 3C 결과를 <b>조회만</b> 한다. 이 서비스는 좌표를
 * 계산하거나 보정하지 않고, 선택한 Block 집합 안에서 재정규화하지도 않는다. 집합 내에서 다시
 * 정규화하면 같은 Block이 함께 고른 Block에 따라 다른 위치로 이동해, 좌표가 "이 Block이 어디에
 * 있는가"가 아니라 "사용자가 무엇을 함께 골랐는가"를 측정하게 된다.</p>
 *
 * <p>5축 점수와 {@code overallScore}는 좌표에 쓰지 않으며, X와 Y를 곱한 단일 순위 점수도
 * 만들지 않는다. 산식의 정본은 PALGAM-AI {@code docs/specs/competitive-positioning.md}다.</p>
 */
@Service
@Transactional(readOnly = true)
public class PositioningMapService {

    private static final int MIN_BLOCKS = 2;
    private static final int MAX_BLOCKS = 10;
    private static final int MAX_NAME_LENGTH = 100;

    /** 좌표는 0~100 스케일로 저장되고 API는 0~1로 내보낸다. */
    private static final BigDecimal AXIS_SCALE = BigDecimal.valueOf(100);

    /** {@code positioning_map_block.relative_x}가 {@code NUMERIC(7,6)}이다. */
    private static final int AXIS_SCALE_DIGITS = 6;

    /** 사용자에게 보이는 이름이므로 KST로 만든다. 응답의 시각이 UTC인 것과 별개다. */
    private static final ZoneId NAME_ZONE = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter DEFAULT_NAME_FORMAT = DateTimeFormatter.ofPattern("yyMMddHHmm");
    private static final String DEFAULT_NAME_SUFFIX = " 포지셔닝 맵";

    private final PositioningMapRepository positioningMapRepository;
    private final PositioningMapBlockRepository positioningMapBlockRepository;
    private final BlockRepository blockRepository;
    private final BlockAnalysisRepository blockAnalysisRepository;
    private final CompetitivePositioningRunRepository runRepository;
    private final CompetitivePositioningCoordinateRepository coordinateRepository;
    private final UserRepository userRepository;

    public PositioningMapService(PositioningMapRepository positioningMapRepository,
                                 PositioningMapBlockRepository positioningMapBlockRepository,
                                 BlockRepository blockRepository,
                                 BlockAnalysisRepository blockAnalysisRepository,
                                 CompetitivePositioningRunRepository runRepository,
                                 CompetitivePositioningCoordinateRepository coordinateRepository,
                                 UserRepository userRepository) {
        this.positioningMapRepository = positioningMapRepository;
        this.positioningMapBlockRepository = positioningMapBlockRepository;
        this.blockRepository = blockRepository;
        this.blockAnalysisRepository = blockAnalysisRepository;
        this.runRepository = runRepository;
        this.coordinateRepository = coordinateRepository;
        this.userRepository = userRepository;
    }

    /** 미리보기. 어떤 행도 생성하지 않는다. */
    public PositioningMapPreviewResponse preview(List<Long> blockIds) {
        List<Long> selection = validateSelection(blockIds);
        Map<Long, Block> blocks = loadBlocks(selection);
        Map<Long, BlockAnalysis> analyses = latestAnalyses(selection);
        Placements placements = resolvePlacements(selection);

        List<PositioningMapPreviewBlockResponse> items = new ArrayList<>(selection.size());
        int placeableCount = 0;
        for (int order = 0; order < selection.size(); order++) {
            Long blockId = selection.get(order);
            Placement placement = placements.of(blockId);
            if (placement.placeable()) {
                placeableCount++;
            }
            items.add(new PositioningMapPreviewBlockResponse(
                    blockId,
                    blocks.get(blockId).getTitle(),
                    JsonNodes.toStringList(blocks.get(blockId).getKeywords()),
                    blocks.get(blockId).getBusinessDivision(),
                    overallScore(analyses.get(blockId)),
                    placement.relativeX(),
                    placement.relativeY(),
                    placement.status(),
                    order));
        }

        // 좌표를 가진 Block이 하나도 없으면 그릴 지도가 없으므로 산식 버전도 의미가 없다.
        String formulaVersion = placeableCount == 0 ? null : placements.formulaVersion();
        return new PositioningMapPreviewResponse(items, formulaVersion, placeableCount);
    }

    /**
     * 맵 저장. 좌표를 스냅샷으로 함께 기록한다.
     *
     * <p>전부 저장하거나 전부 거부한다. 사용자가 고른 조합이 곧 맵이므로 서버가 일부를 빼면
     * 다른 맵이 된다.</p>
     */
    @Transactional
    public PositioningMapCreateResponse create(Long userId, String name, List<Long> blockIds) {
        List<Long> selection = validateSelection(blockIds);
        Map<Long, Block> blocks = loadBlocks(selection);
        Placements placements = resolvePlacements(selection);
        rejectUnplaceable(selection, placements);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTHENTICATION_REQUIRED));

        PositioningMap map = positioningMapRepository.save(
                new PositioningMap(user, resolveName(name), placements.formulaVersion()));

        List<PositioningMapBlock> mapBlocks = new ArrayList<>(selection.size());
        for (int order = 0; order < selection.size(); order++) {
            Long blockId = selection.get(order);
            Placement placement = placements.of(blockId);
            mapBlocks.add(new PositioningMapBlock(
                    map, blocks.get(blockId), placement.relativeX(), placement.relativeY(), order));
        }
        positioningMapBlockRepository.saveAll(mapBlocks);
        positioningMapRepository.flush();

        return new PositioningMapCreateResponse(
                map.getId(), map.getName(), mapBlocks.size(), map.getCreatedAt(), map.getUpdatedAt());
    }

    public PositioningMapListResponse findMaps(Long userId) {
        List<PositioningMap> maps = positioningMapRepository.findByUserIdOrderByUpdatedAtDescIdDesc(userId);
        if (maps.isEmpty()) {
            return new PositioningMapListResponse(List.of());
        }

        Map<Long, Long> blockCounts = positioningMapBlockRepository
                .countByPositioningMapIds(maps.stream().map(PositioningMap::getId).toList())
                .stream()
                .collect(Collectors.toMap(PositioningMapBlockCount::mapId, PositioningMapBlockCount::count));

        return new PositioningMapListResponse(maps.stream()
                .map(map -> new PositioningMapSummaryResponse(
                        map.getId(),
                        map.getName(),
                        blockCounts.getOrDefault(map.getId(), 0L),
                        map.getCreatedAt(),
                        map.getUpdatedAt()))
                .toList());
    }

    /** 상세. 좌표는 저장 당시 값이며 재계산하지 않는다. */
    public PositioningMapDetailResponse findMap(Long userId, Long mapId) {
        PositioningMap map = ownedMap(userId, mapId);
        List<PositioningMapBlock> mapBlocks =
                positioningMapBlockRepository.findByPositioningMapIdOrderByDisplayOrderAsc(mapId);
        List<Long> blockIds = mapBlocks.stream().map(mapBlock -> mapBlock.getBlock().getId()).toList();
        Map<Long, BlockAnalysis> analyses = latestAnalyses(blockIds);

        // 제목·키워드·점수는 현재 값을 보여 준다. 맵은 그때의 배치를 보존하지만 Block 자체의
        // 최신 정보를 숨길 이유는 없다.
        List<PositioningMapSavedBlockResponse> items = mapBlocks.stream()
                .map(mapBlock -> new PositioningMapSavedBlockResponse(
                        mapBlock.getBlock().getId(),
                        mapBlock.getBlock().getTitle(),
                        JsonNodes.toStringList(mapBlock.getBlock().getKeywords()),
                        mapBlock.getBlock().getBusinessDivision(),
                        overallScore(analyses.get(mapBlock.getBlock().getId())),
                        mapBlock.getRelativeX(),
                        mapBlock.getRelativeY(),
                        mapBlock.getDisplayOrder()))
                .toList();

        return new PositioningMapDetailResponse(
                map.getId(),
                map.getName(),
                items,
                map.getCoordinateFormulaVersion(),
                map.getCreatedAt(),
                map.getUpdatedAt());
    }

    @Transactional
    public PositioningMapRenameResponse rename(Long userId, Long mapId, String name) {
        PositioningMap map = ownedMap(userId, mapId);
        map.rename(requireName(name));
        positioningMapRepository.flush();
        return new PositioningMapRenameResponse(map.getId(), map.getName(), map.getUpdatedAt());
    }

    /** 삭제. ERD가 FK 삭제 cascade를 정의하지 않았으므로 순서를 애플리케이션이 보장한다. */
    @Transactional
    public void delete(Long userId, Long mapId) {
        PositioningMap map = ownedMap(userId, mapId);
        positioningMapBlockRepository.deleteByPositioningMapId(map.getId());
        positioningMapRepository.delete(map);
        // 부모 삭제까지 이 트랜잭션 안에서 끝낸다. 커밋 시점까지 미루면 FK 위반 여부가
        // 요청 처리 밖에서 드러난다.
        positioningMapRepository.flush();
    }

    private PositioningMap ownedMap(Long userId, Long mapId) {
        // 타인 맵과 없는 맵을 같은 404로 응답한다. 403은 "그 맵은 있고 네 것이 아니다"를
        // 알려 주므로 맵 ID를 훑어 다른 사용자의 저장 개수를 추정할 수 있다.
        return positioningMapRepository.findByIdAndUserId(mapId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.POSITIONING_MAP_NOT_FOUND));
    }

    private List<Long> validateSelection(List<Long> blockIds) {
        if (blockIds == null) {
            throw new BusinessException(ErrorCode.POSITIONING_MAP_INVALID_SELECTION,
                    Map.of("reason", "blockIds는 필수입니다."));
        }
        if (blockIds.stream().anyMatch(java.util.Objects::isNull)) {
            throw new BusinessException(ErrorCode.POSITIONING_MAP_INVALID_SELECTION,
                    Map.of("reason", "blockIds에 null을 포함할 수 없습니다."));
        }
        if (blockIds.size() < MIN_BLOCKS || blockIds.size() > MAX_BLOCKS) {
            throw new BusinessException(ErrorCode.POSITIONING_MAP_INVALID_SELECTION,
                    Map.of("reason", "blockIds는 %d~%d개여야 합니다.".formatted(MIN_BLOCKS, MAX_BLOCKS),
                            "requested", blockIds.size()));
        }
        if (new LinkedHashSet<>(blockIds).size() != blockIds.size()) {
            throw new BusinessException(ErrorCode.POSITIONING_MAP_INVALID_SELECTION,
                    Map.of("reason", "blockIds에 중복이 있습니다."));
        }
        return List.copyOf(blockIds);
    }

    private Map<Long, Block> loadBlocks(List<Long> blockIds) {
        Map<Long, Block> found = blockRepository.findAllById(blockIds).stream()
                .collect(Collectors.toMap(Block::getId, Function.identity()));
        List<Long> missing = blockIds.stream().filter(id -> !found.containsKey(id)).toList();
        if (!missing.isEmpty()) {
            throw new BusinessException(ErrorCode.BLOCK_NOT_FOUND, Map.of("blockIds", missing));
        }
        return found;
    }

    private Map<Long, BlockAnalysis> latestAnalyses(Collection<Long> blockIds) {
        if (blockIds.isEmpty()) {
            return Map.of();
        }
        return blockAnalysisRepository.findLatestByBlockIds(blockIds).stream()
                .collect(Collectors.toMap(analysis -> analysis.getBlock().getId(), Function.identity()));
    }

    private BigDecimal overallScore(BlockAnalysis analysis) {
        return analysis == null ? null : analysis.getOverallScore();
    }

    /**
     * 최신 실행 하나를 고른 뒤 그 실행의 좌표만 읽는다.
     *
     * <p>실행이 다르면 {@code formulaVersion}이 다르고, 서로 다른 버전의 좌표는 같은 지도에
     * 그릴 수 없다. 그래서 Block마다 각자의 최신 좌표를 모으지 않는다.</p>
     */
    private Placements resolvePlacements(List<Long> blockIds) {
        CompetitivePositioningRun run = runRepository.findFirstByOrderByGeneratedAtDescIdDesc().orElse(null);
        if (run == null) {
            return new Placements(Map.of(), null);
        }

        Map<Long, Placement> byBlockId = new LinkedHashMap<>();
        for (CompetitivePositioningCoordinate coordinate
                : coordinateRepository.findByRunIdAndBlockIdIn(run.getId(), blockIds)) {
            byBlockId.put(coordinate.getBlock().getId(), toPlacement(coordinate));
        }
        return new Placements(byBlockId, run.getFormulaVersion());
    }

    private Placement toPlacement(CompetitivePositioningCoordinate coordinate) {
        PositioningCoordinateStatus status = PositioningCoordinateStatus.from(coordinate.getStatus());
        boolean ready = coordinate.getStatus() == CoordinateStatus.READY
                || coordinate.getStatus() == CoordinateStatus.READY_PARTIAL_BASIS;
        // LOW_ACTIVITY는 X만 유효해 2차원 지도에 올릴 수 없고, 결핍 기준값이 없어 Y가 비는
        // 경우도 있다. 어느 쪽이든 좌표 한 쌍이 서지 않으므로 배치 대상이 아니다.
        if (!ready || coordinate.getMarketActivityX() == null || coordinate.getLgDeficitY() == null) {
            return new Placement(status, null, null);
        }
        return new Placement(status, toAxis(coordinate.getMarketActivityX()), toAxis(coordinate.getLgDeficitY()));
    }

    private BigDecimal toAxis(BigDecimal value) {
        return value.divide(AXIS_SCALE, AXIS_SCALE_DIGITS, RoundingMode.HALF_UP);
    }

    private void rejectUnplaceable(List<Long> blockIds, Placements placements) {
        List<Map<String, Object>> rejected = new ArrayList<>();
        for (Long blockId : blockIds) {
            Placement placement = placements.of(blockId);
            if (!placement.placeable()) {
                rejected.add(Map.of("blockId", blockId, "coordinateStatus", placement.status().name()));
            }
        }
        if (!rejected.isEmpty()) {
            throw new BusinessException(ErrorCode.POSITIONING_MAP_COORDINATE_UNAVAILABLE,
                    Map.of("blocks", rejected));
        }
    }

    /** 저장은 이름 생략을 허용한다. 비어 있으면 기본명을 적용한다. */
    private String resolveName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            return ZonedDateTime.now(NAME_ZONE).format(DEFAULT_NAME_FORMAT) + DEFAULT_NAME_SUFFIX;
        }
        return validateLength(trimmed);
    }

    /** 이름 수정은 생략을 허용하지 않는다. 이름을 바꾸는 요청에 기본명을 적용하지 않는다. */
    private String requireName(String name) {
        String trimmed = name == null ? "" : name.trim();
        if (trimmed.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    Map.of("field", "name", "reason", "이름은 공백일 수 없습니다."));
        }
        return validateLength(trimmed);
    }

    private String validateLength(String trimmed) {
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new BusinessException(ErrorCode.INVALID_INPUT,
                    Map.of("field", "name", "reason", "이름은 %d자를 넘을 수 없습니다.".formatted(MAX_NAME_LENGTH)));
        }
        return trimmed;
    }

    /** 한 실행에서 읽은 Block별 배치. 좌표가 없는 Block은 {@link #UNAVAILABLE_PLACEMENT}다. */
    private record Placements(Map<Long, Placement> byBlockId, String formulaVersion) {

        Placement of(Long blockId) {
            return byBlockId.getOrDefault(blockId, UNAVAILABLE_PLACEMENT);
        }
    }

    private record Placement(PositioningCoordinateStatus status, BigDecimal relativeX, BigDecimal relativeY) {

        boolean placeable() {
            return relativeX != null && relativeY != null;
        }
    }

    private static final Placement UNAVAILABLE_PLACEMENT =
            new Placement(PositioningCoordinateStatus.UNAVAILABLE, null, null);
}
