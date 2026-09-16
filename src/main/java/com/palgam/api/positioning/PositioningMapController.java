package com.palgam.api.positioning;

import com.palgam.api.positioning.dto.PositioningMapCreateRequest;
import com.palgam.api.positioning.dto.PositioningMapCreateResponse;
import com.palgam.api.positioning.dto.PositioningMapDetailResponse;
import com.palgam.api.positioning.dto.PositioningMapListResponse;
import com.palgam.api.positioning.dto.PositioningMapPreviewRequest;
import com.palgam.api.positioning.dto.PositioningMapPreviewResponse;
import com.palgam.api.positioning.dto.PositioningMapRenameRequest;
import com.palgam.api.positioning.dto.PositioningMapRenameResponse;
import com.palgam.application.positioning.PositioningMapService;
import com.palgam.global.common.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/positioning-maps")
@Tag(name = "PositioningMap", description = "경쟁 포지셔닝 맵 미리보기와 저장")
public class PositioningMapController {

    private final PositioningMapService positioningMapService;

    public PositioningMapController(PositioningMapService positioningMapService) {
        this.positioningMapService = positioningMapService;
    }

    @PostMapping("/preview")
    @Operation(
            summary = "포지셔닝 맵 미리보기 생성",
            description = """
                    선택한 Block의 표시 정보와 3C 좌표를 반환한다. 아무것도 저장하지 않는다.
                    좌표가 없는 Block도 coordinateStatus와 함께 돌려주며, 좌표는 null이고 0이 아니다.
                    선택한 집합 안에서 좌표를 재정규화하지 않는다.
                    """)
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PositioningMapPreviewResponse> preview(
            @AuthenticationPrincipal Long userId,
            @RequestBody PositioningMapPreviewRequest request) {
        return ApiResponse.ok(positioningMapService.preview(request.blockIds()));
    }

    @PostMapping
    @Operation(
            summary = "포지셔닝 맵 저장",
            description = """
                    선택한 Block을 저장 맵으로 등록하고 좌표와 산식 버전을 스냅샷으로 남긴다.
                    좌표가 없는 Block이 하나라도 있으면 맵을 만들지 않고 POSITIONING_MAP_003으로 거부한다.
                    name이 비어 있으면 KST 기준 기본명을 적용한다.
                    """)
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PositioningMapCreateResponse> create(
            @AuthenticationPrincipal Long userId,
            @RequestBody PositioningMapCreateRequest request) {
        return ApiResponse.ok(positioningMapService.create(userId, request.name(), request.blockIds()));
    }

    @GetMapping
    @Operation(
            summary = "저장한 포지셔닝 맵 목록 조회",
            description = "본인이 저장한 맵을 updatedAt 내림차순으로 반환한다. 없으면 빈 배열이다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PositioningMapListResponse> findMaps(@AuthenticationPrincipal Long userId) {
        return ApiResponse.ok(positioningMapService.findMaps(userId));
    }

    @GetMapping("/{mapId}")
    @Operation(
            summary = "저장한 포지셔닝 맵 상세 조회",
            description = """
                    저장 당시 좌표를 그대로 반환한다. 3C가 재산출되어도 저장 좌표는 변하지 않는다.
                    제목·키워드·점수는 현재 Block 값이다.
                    """)
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PositioningMapDetailResponse> findMap(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long mapId) {
        return ApiResponse.ok(positioningMapService.findMap(userId, mapId));
    }

    @PatchMapping("/{mapId}")
    @Operation(
            summary = "포지셔닝 맵 이름 수정",
            description = "이름만 수정한다. Block 구성과 좌표는 바뀌지 않는다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<PositioningMapRenameResponse> rename(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long mapId,
            @RequestBody PositioningMapRenameRequest request) {
        return ApiResponse.ok(positioningMapService.rename(userId, mapId, request.name()));
    }

    @DeleteMapping("/{mapId}")
    @Operation(
            summary = "포지셔닝 맵 삭제",
            description = "맵과 Block 배치를 삭제한다. 이미 없는 맵과 타인 맵은 같은 404다.")
    @SecurityRequirement(name = "bearerAuth")
    public ApiResponse<Void> delete(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long mapId) {
        positioningMapService.delete(userId, mapId);
        return ApiResponse.ok();
    }
}
