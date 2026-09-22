package com.palgam.api.positioning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.analysis.BlockAnalysis;
import com.palgam.domain.analysis.BlockAnalysisRepository;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.security.JwtProvider;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 포지셔닝 맵 API 계약 테스트.
 *
 * <p>상세 점수는 Python 파이프라인이 적재하는 값이므로 고정 fixture를 SQL로 넣는다.
 * 외부 API·유료 AI 호출 없이 통과한다.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, PositioningMapControllerIntegrationTest.JdbcTemplateConfiguration.class})
class PositioningMapControllerIntegrationTest {

    private static final Instant GENERATED_AT = Instant.parse("2026-09-15T07:30:11Z");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BlockRepository blockRepository;

    @Autowired
    private BlockAnalysisRepository blockAnalysisRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JwtProvider jwtProvider;

    private User owner;
    private String accessToken;

    @BeforeEach
    void seedUser() {
        owner = userRepository.save(new User(
                "map-test-" + System.nanoTime(), "포지셔닝 맵 테스트", null, BusinessDivision.LIVING_SOLUTION, "hash"));
        accessToken = jwtProvider.createAccessToken(owner.getId());
    }

    @Test
    @DisplayName("인증 없이 호출하면 401과 AUTH_002를 반환한다")
    void rejectsUnauthenticatedRequest() throws Exception {
        mockMvc.perform(get("/api/positioning-maps"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("미리보기가 최신 시장성과 LG 기회도를 100으로 나누고 요청 순서를 유지한다")
    void previewReturnsScaledCoordinatesInRequestOrder() throws Exception {
        Block first = saveBlock("좌표 있는 블록");
        Block second = saveBlock("좌표 있는 블록 2");
        insertDetailSnapshot(first.getId(), 1, "100.00", "39.45");
        insertDetailSnapshot(second.getId(), 1, "84.68", "0.00", "96.00");

        mockMvc.perform(preview(second.getId(), first.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.blocks[0].blockId").value(second.getId()))
                .andExpect(jsonPath("$.data.blocks[0].displayOrder").value(0))
                .andExpect(jsonPath("$.data.blocks[0].relativeX").value(0.846800))
                .andExpect(jsonPath("$.data.blocks[0].relativeY").value(0.000000))
                .andExpect(jsonPath("$.data.blocks[0].coordinateStatus").value("READY"))
                .andExpect(jsonPath("$.data.blocks[0].overallScore").value(96.00))
                .andExpect(jsonPath("$.data.blocks[0].businessDivision").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.blocks[0].relationType").doesNotExist())
                .andExpect(jsonPath("$.data.blocks[1].blockId").value(first.getId()))
                .andExpect(jsonPath("$.data.blocks[1].displayOrder").value(1))
                .andExpect(jsonPath("$.data.blocks[1].relativeX").value(1.000000))
                .andExpect(jsonPath("$.data.blocks[1].relativeY").value(0.394500))
                .andExpect(jsonPath("$.data.blocks[1].coordinateStatus").value("READY"))
                .andExpect(jsonPath("$.data.placeableCount").value(2))
                .andExpect(jsonPath("$.data.formulaVersion").value("block-detail-market-lg-opportunity-v1"));

        // 미리보기는 아무것도 저장하지 않는다.
        assertThat(jdbcTemplate.queryForObject("select count(*) from positioning_map", Integer.class)).isZero();
    }

    @Test
    @Transactional
    @DisplayName("블록별 최대 version 상세 스냅샷의 시장성과 LG 기회도를 사용한다")
    void usesLatestDetailSnapshotCoordinates() throws Exception {
        Block first = saveBlock("최신 상세 점수를 쓰는 첫 블록");
        Block second = saveBlock("최신 상세 점수를 쓰는 둘째 블록");
        insertDetailSnapshot(first.getId(), 1, "84.68", "39.45");
        insertDetailSnapshot(first.getId(), 2, "99.99", "1.00");
        insertDetailSnapshot(second.getId(), 1, "20.00", "80.00");

        mockMvc.perform(preview(first.getId(), second.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.blocks[0].relativeX").value(0.999900))
                .andExpect(jsonPath("$.data.blocks[0].relativeY").value(0.010000))
                .andExpect(jsonPath("$.data.blocks[1].relativeX").value(0.200000))
                .andExpect(jsonPath("$.data.blocks[1].relativeY").value(0.800000));
    }

    @Test
    @Transactional
    @DisplayName("시장성이나 LG 기회도가 없으면 좌표가 null이고 UNAVAILABLE이다")
    void previewExplainsMissingCoordinates() throws Exception {
        Block ready = saveBlock("좌표 있는 블록");
        Block missingOpportunity = saveBlock("LG 기회도 없는 블록");
        Block unavailable = saveBlock("상세 결과 없는 블록");
        insertDetailSnapshot(ready.getId(), 1, "100.00", "39.45");
        insertDetailSnapshot(missingOpportunity.getId(), 1, "12.30", null);

        mockMvc.perform(preview(ready.getId(), missingOpportunity.getId(), unavailable.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.blocks[1].relativeX").doesNotExist())
                .andExpect(jsonPath("$.data.blocks[1].relativeY").doesNotExist())
                .andExpect(jsonPath("$.data.blocks[1].coordinateStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.data.blocks[2].coordinateStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.data.placeableCount").value(1));
    }

    @Test
    @Transactional
    @DisplayName("상세 좌표 점수가 하나도 없으면 formulaVersion이 null이다")
    void previewWithoutAnyCoordinateHasNoFormulaVersion() throws Exception {
        Block first = saveBlock("좌표 없는 블록");
        Block second = saveBlock("좌표 없는 블록 2");

        mockMvc.perform(preview(first.getId(), second.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.formulaVersion").doesNotExist())
                .andExpect(jsonPath("$.data.placeableCount").value(0));
    }

    @Test
    @Transactional
    @DisplayName("blockIds가 2개 미만이거나 10개 초과이거나 중복이면 400 POSITIONING_MAP_002다")
    void rejectsInvalidSelection() throws Exception {
        Block block = saveBlock("선택 검증 블록");

        mockMvc.perform(preview(block.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("POSITIONING_MAP_002"));

        mockMvc.perform(preview(block.getId(), block.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("POSITIONING_MAP_002"));

        Long[] tooMany = new Long[11];
        for (int index = 0; index < tooMany.length; index++) {
            tooMany[index] = (long) (index + 1);
        }
        mockMvc.perform(preview(tooMany))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("POSITIONING_MAP_002"));
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 blockId가 있으면 404 BLOCK_001이다")
    void rejectsUnknownBlock() throws Exception {
        Block block = saveBlock("존재하는 블록");

        mockMvc.perform(preview(block.getId(), 9_999_999L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("BLOCK_001"));
    }

    @Test
    @Transactional
    @DisplayName("이름을 비우고 저장하면 KST 기준 기본명이 적용된다")
    void savesWithDefaultName() throws Exception {
        Block first = saveBlock("저장 블록");
        Block second = saveBlock("저장 블록 2");
        insertDetailSnapshot(first.getId(), 1, "100.00", "39.45");
        insertDetailSnapshot(second.getId(), 1, "84.68", "0.00");

        mockMvc.perform(post("/api/positioning-maps")
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"   \", \"blockIds\": [%d, %d]}".formatted(first.getId(), second.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.blockCount").value(2))
                .andExpect(jsonPath("$.data.name").value(org.hamcrest.Matchers.matchesPattern("\\d{10} 포지셔닝 맵")))
                .andExpect(jsonPath("$.data.createdAt").exists());
    }

    @Test
    @Transactional
    @DisplayName("좌표 없는 블록이 포함된 저장 요청은 400 POSITIONING_MAP_003이며 맵을 만들지 않는다")
    void rejectsSavingBlockWithoutCoordinate() throws Exception {
        Block ready = saveBlock("저장 가능 블록");
        Block notComparable = saveBlock("비교 불가 블록");
        insertDetailSnapshot(ready.getId(), 1, "100.00", "39.45");
        insertDetailSnapshot(notComparable.getId(), 1, null, null);

        mockMvc.perform(post("/api/positioning-maps")
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"blockIds\": [%d, %d]}".formatted(ready.getId(), notComparable.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("POSITIONING_MAP_003"))
                .andExpect(jsonPath("$.error.detail.blocks[0].blockId").value(notComparable.getId()))
                .andExpect(jsonPath("$.error.detail.blocks[0].coordinateStatus").value("UNAVAILABLE"));

        assertThat(jdbcTemplate.queryForObject("select count(*) from positioning_map", Integer.class)).isZero();
    }

    @Test
    @Transactional
    @DisplayName("상세 조회는 저장 당시 좌표를 반환하고 상세 점수 재산출에도 바뀌지 않는다")
    void detailKeepsSavedSnapshot() throws Exception {
        Block first = saveBlock("스냅샷 블록");
        Block second = saveBlock("스냅샷 블록 2");
        insertDetailSnapshot(first.getId(), 1, "100.00", "39.45");
        insertDetailSnapshot(second.getId(), 1, "84.68", "0.00");
        long mapId = createMap("9월 신사업 후보", first.getId(), second.getId());

        // 이후 재산출로 점수가 바뀌어도 저장 맵은 그대로다.
        insertDetailSnapshot(first.getId(), 2, "10.00", "90.00");
        insertDetailSnapshot(second.getId(), 2, "20.00", "80.00");

        mockMvc.perform(get("/api/positioning-maps/{mapId}", mapId).header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("9월 신사업 후보"))
                .andExpect(jsonPath("$.data.formulaVersion").value("block-detail-market-lg-opportunity-v1"))
                .andExpect(jsonPath("$.data.blocks[0].blockId").value(first.getId()))
                .andExpect(jsonPath("$.data.blocks[0].relativeX").value(1.000000))
                .andExpect(jsonPath("$.data.blocks[0].relativeY").value(0.394500))
                .andExpect(jsonPath("$.data.blocks[0].displayOrder").value(0))
                .andExpect(jsonPath("$.data.blocks[0].businessDivision").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.blocks[0].relationType").doesNotExist())
                .andExpect(jsonPath("$.data.blocks[0].coordinateStatus").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("목록은 본인 맵만 updatedAt 내림차순, 같은 시각은 id 내림차순으로 반환한다")
    void listReturnsOnlyOwnMaps() throws Exception {
        Block first = saveBlock("목록 블록");
        Block second = saveBlock("목록 블록 2");
        insertDetailSnapshot(first.getId(), 1, "100.00", "39.45");
        insertDetailSnapshot(second.getId(), 1, "84.68", "0.00");
        long firstCreated = createMap("먼저 만든 맵", first.getId(), second.getId());
        long secondCreated = createMap("나중 맵", first.getId(), second.getId());
        long thirdCreated = createMap("마지막 맵", first.getId(), second.getId());
        insertOtherUsersMap();

        // 정렬 기준이 updatedAt인지 id인지 구분되려면 둘이 어긋나 있어야 한다.
        // 가장 먼저 만든 맵을 가장 최근 수정으로 두고, 나머지 둘은 수정 시각을 같게 둔다.
        touch(firstCreated, GENERATED_AT.plusSeconds(3600));
        touch(secondCreated, GENERATED_AT);
        touch(thirdCreated, GENERATED_AT);

        mockMvc.perform(get("/api/positioning-maps").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maps.length()").value(3))
                // updatedAt이 가장 최근인 맵이 id가 가장 작아도 먼저 온다.
                .andExpect(jsonPath("$.data.maps[0].id").value(firstCreated))
                .andExpect(jsonPath("$.data.maps[0].blockCount").value(2))
                // 같은 시각끼리는 id 내림차순이다.
                .andExpect(jsonPath("$.data.maps[1].id").value(thirdCreated))
                .andExpect(jsonPath("$.data.maps[2].id").value(secondCreated));
    }

    @Test
    @Transactional
    @DisplayName("목록은 사업부 4종을 모두 포함한 divisionCounts를 반환하고 합이 blockCount다")
    void listReturnsDivisionCounts() throws Exception {
        Block living = saveBlock("리빙 블록", BusinessDivision.LIVING_SOLUTION);
        Block livingSecond = saveBlock("리빙 블록 2", BusinessDivision.LIVING_SOLUTION);
        Block kitchen = saveBlock("키친 블록", BusinessDivision.KITCHEN_SOLUTION);
        insertDetailSnapshot(living.getId(), 1, "100.00", "39.45");
        insertDetailSnapshot(livingSecond.getId(), 1, "84.68", "0.00");
        insertDetailSnapshot(kitchen.getId(), 1, "20.00", "80.00");
        createMap("사업부 집계 맵", living.getId(), livingSecond.getId(), kitchen.getId());

        mockMvc.perform(get("/api/positioning-maps").header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maps[0].blockCount").value(3))
                .andExpect(jsonPath("$.data.maps[0].divisionCounts.LIVING_SOLUTION").value(2))
                .andExpect(jsonPath("$.data.maps[0].divisionCounts.KITCHEN_SOLUTION").value(1))
                // 포함되지 않은 사업부도 0으로 내려준다. 키가 빠지면 화면이 0과 미지를 구분할 수 없다.
                .andExpect(jsonPath("$.data.maps[0].divisionCounts.BUILTIN_COOKING").value(0))
                .andExpect(jsonPath("$.data.maps[0].divisionCounts.COMPONENT_SOLUTION").value(0));
    }

    @Test
    @Transactional
    @DisplayName("이름 수정은 공백뿐이면 400이고 성공하면 이름이 바뀐다")
    void renamesMap() throws Exception {
        long mapId = createMapWithCoordinates("이름 수정 맵");

        mockMvc.perform(patch("/api/positioning-maps/{mapId}", mapId)
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"));

        mockMvc.perform(patch("/api/positioning-maps/{mapId}", mapId)
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"9월 신사업 검토 맵\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("9월 신사업 검토 맵"))
                .andExpect(jsonPath("$.data.updatedAt").exists());
    }

    @Test
    @Transactional
    @DisplayName("삭제하면 Block 배치까지 지워지고 응답에 data가 없다")
    void deletesMapWithBlocks() throws Exception {
        long mapId = createMapWithCoordinates("삭제할 맵");

        mockMvc.perform(delete("/api/positioning-maps/{mapId}", mapId).header(HttpHeaders.AUTHORIZATION, bearer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data").doesNotExist());

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from positioning_map_block where positioning_map_id = ?", Integer.class, mapId))
                .isZero();
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from positioning_map where id = ?", Integer.class, mapId))
                .isZero();
    }

    @Test
    @Transactional
    @DisplayName("타인 맵과 없는 맵은 조회·수정·삭제 모두에서 같은 404 POSITIONING_MAP_001이다")
    void hidesOtherUsersMap() throws Exception {
        long otherMapId = insertOtherUsersMap();
        long missingMapId = 9_999_999L;

        // 작업마다 응답이 갈리면 맵의 존재 여부가 드러난다. 세 작업 모두 같은 404여야 한다.
        for (long mapId : new long[]{otherMapId, missingMapId}) {
            mockMvc.perform(get("/api/positioning-maps/{mapId}", mapId).header(HttpHeaders.AUTHORIZATION, bearer()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("POSITIONING_MAP_001"));

            mockMvc.perform(patch("/api/positioning-maps/{mapId}", mapId)
                            .header(HttpHeaders.AUTHORIZATION, bearer())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"name\": \"남의 맵 이름\"}"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("POSITIONING_MAP_001"));

            mockMvc.perform(delete("/api/positioning-maps/{mapId}", mapId)
                            .header(HttpHeaders.AUTHORIZATION, bearer()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error.code").value("POSITIONING_MAP_001"));
        }

        // 거부된 요청이 타인 맵을 건드리지 않았다.
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from positioning_map where id = ?", Integer.class, otherMapId))
                .isEqualTo(1);
    }

    private org.springframework.test.web.servlet.RequestBuilder preview(Long... blockIds) {
        StringBuilder ids = new StringBuilder();
        for (int index = 0; index < blockIds.length; index++) {
            if (index > 0) {
                ids.append(", ");
            }
            ids.append(blockIds[index]);
        }
        return post("/api/positioning-maps/preview")
                .header(HttpHeaders.AUTHORIZATION, bearer())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"blockIds\": [" + ids + "]}");
    }

    private long createMapWithCoordinates(String name) throws Exception {
        Block first = saveBlock(name + " 블록");
        Block second = saveBlock(name + " 블록 2");
        insertDetailSnapshot(first.getId(), 1, "100.00", "39.45");
        insertDetailSnapshot(second.getId(), 1, "84.68", "0.00");
        return createMap(name, first.getId(), second.getId());
    }

    private long createMap(String name, Long... blockIds) throws Exception {
        StringBuilder ids = new StringBuilder();
        for (int index = 0; index < blockIds.length; index++) {
            if (index > 0) {
                ids.append(", ");
            }
            ids.append(blockIds[index]);
        }
        mockMvc.perform(post("/api/positioning-maps")
                        .header(HttpHeaders.AUTHORIZATION, bearer())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"%s\", \"blockIds\": [%s]}".formatted(name, ids)))
                .andExpect(status().isOk());
        return jdbcTemplate.queryForObject(
                "select id from positioning_map where name = ? order by id desc limit 1", Long.class, name);
    }

    /** 정렬 계약을 보려면 수정 시각을 직접 어긋나게 둬야 한다. */
    private void touch(long mapId, java.time.Instant updatedAt) {
        jdbcTemplate.update(
                "update positioning_map set updated_at = ? where id = ?",
                Timestamp.from(updatedAt),
                mapId);
    }

    private long insertOtherUsersMap() {
        User other = userRepository.save(new User(
                "other-" + System.nanoTime(), "타인", null, BusinessDivision.LIVING_SOLUTION, "hash"));
        String name = "타인 맵 " + System.nanoTime();
        jdbcTemplate.update(
                """
                insert into positioning_map (user_id, name, coordinate_formula_version, created_at, updated_at)
                values (?, ?, ?, ?, ?)
                """,
                other.getId(), name, "block-detail-market-lg-opportunity-v1",
                Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        return jdbcTemplate.queryForObject("select id from positioning_map where name = ?", Long.class, name);
    }

    /**
     * 좌표 입력만 달라지는 상세 스냅샷 fixture.
     *
     * <p>{@code market_score}와 {@code lg_opportunity_score}는 스키마 CHECK가 요구하는 하위 입력을
     * 함께 채워야 저장된다. 좌표 계약은 두 점수의 유무만 보므로 상세 상태는 {@code PARTIAL}로
     * 고정하고 {@code overall_score}는 비워 둔다.</p>
     */
    private void insertDetailSnapshot(long blockId, int version, String marketScore, String lgOpportunityScore) {
        insertDetailSnapshot(blockId, version, marketScore, lgOpportunityScore, null);
    }

    private void insertDetailSnapshot(long blockId, int version, String marketScore, String lgOpportunityScore, String overallScore) {
        Instant analyzedAt = GENERATED_AT.plusSeconds(version);
        BigDecimal market = marketScore == null ? null : new BigDecimal(marketScore);
        BigDecimal opportunity = lgOpportunityScore == null ? null : new BigDecimal(lgOpportunityScore);
        BigDecimal marketInput = market == null ? null : new BigDecimal("50.000000");
        BigDecimal opportunityInput = opportunity == null ? null : new BigDecimal("50.000000");
        BigDecimal overall = overallScore == null ? null : new BigDecimal(overallScore);
        String status = overall != null ? "READY" : "PARTIAL";
        BigDecimal gapScore = "READY".equals(status) ? BigDecimal.ZERO : opportunityInput;
        jdbcTemplate.update(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status,
                    overall_score, customer_evidence_score,
                    market_score, market_size_relative_score, recent_growth_relative_score,
                    forecast_growth_relative_score,
                    lg_opportunity_score, fit_score, competition_gap_score,
                    technology_fit_score, customer_channel_fit_score, portfolio_fit_score,
                    gap_status, historical_cagr_note,
                    channels, related_products, related_technologies, internal_checks,
                    analyzed_at, created_at, updated_at
                ) values (
                    ?, ?, 'absolute-v2', 'positioning-regression-v1', ?,
                    ?, case when ? = 'READY' then 70.00 else null end,
                    ?, ?, ?,
                    ?,
                    ?, ?, ?,
                    ?, ?, ?,
                    case when ? = 'READY' then 'CONFIRMED' else null end,
                    '포지셔닝 테스트 fixture',
                    '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb,
                    ?, ?, ?
                )
                """,
                blockId,
                version,
                status,
                overall,
                status,
                market,
                marketInput,
                marketInput,
                marketInput,
                opportunity,
                opportunityInput,
                gapScore,
                opportunityInput,
                opportunityInput,
                opportunityInput,
                status,
                Timestamp.from(analyzedAt),
                Timestamp.from(analyzedAt),
                Timestamp.from(analyzedAt));
    }

    private Block saveBlock(String title) {
        return saveBlock(title, BusinessDivision.LIVING_SOLUTION);
    }

    private Block saveBlock(String title, BusinessDivision businessDivision) {
        return blockRepository.save(new Block(
                title,
                "포지셔닝 맵 fixture",
                businessDivision,
                JsonNodeFactory.instance.arrayNode().add("키워드")));
    }

    private void saveAnalysis(Block block, BigDecimal overallScore) {
        blockAnalysisRepository.save(new BlockAnalysis(
                block,
                1,
                overallScore,
                BigDecimal.valueOf(1.00),
                null,
                JsonNodeFactory.instance.arrayNode(),
                JsonNodeFactory.instance.arrayNode(),
                Instant.parse("2026-09-12T13:15:06Z")));
    }

    private String bearer() {
        return "Bearer " + accessToken;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class JdbcTemplateConfiguration {

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }
    }
}
