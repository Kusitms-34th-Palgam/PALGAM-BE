package com.palgam.api.bookmark;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class BookmarkIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private BlockRepository blockRepository;

    @Autowired
    private BlockAnalysisRepository blockAnalysisRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private User seededUser;
    private String accessToken;
    private Block robotVacuum;
    private Block washer;

    @BeforeEach
    void seedData() {
        long unique = System.nanoTime();
        seededUser = userRepository.save(new User(
                "bookmark-test-" + unique, "테스트 사용자", "bookmark-test-" + unique + "@example.com",
                BusinessDivision.LIVING_SOLUTION, passwordEncoder.encode("password")));
        accessToken = jwtProvider.createAccessToken(seededUser.getId());

        robotVacuum = blockRepository.save(new Block(
                "로봇팔 청소기", "장애물을 치우는 로봇청소기", BusinessDivision.LIVING_SOLUTION,
                JsonNodeFactory.instance.arrayNode().add("robot_vacuum").add("로봇팔")));
        insertDetailSnapshot(robotVacuum.getId(), 1, "READY", null, null, "35.71");

        washer = blockRepository.save(new Block(
                "3드럼 세탁기", "분리세탁 지원 세탁기", BusinessDivision.LIVING_SOLUTION,
                JsonNodeFactory.instance.arrayNode().add("laundry")));
    }

    @Test
    @Transactional
    @DisplayName("북마크 항목에 사업부와 최신 트렌드 점수를 반환하고 제거된 필드는 노출하지 않는다")
    void registersAndAppearsInList() throws Exception {
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(robotVacuum.getId()))
                .andExpect(jsonPath("$.data.items[0].title").value("로봇팔 청소기"))
                .andExpect(jsonPath("$.data.items[0].businessDivision").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.items[0].keywords[0]").value("robot_vacuum"))
                .andExpect(jsonPath("$.data.items[0].overallScore").value(35.71))
                .andExpect(jsonPath("$.data.items[0].assessmentNotice").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.items[0].relationType").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].lgConnection").doesNotExist())
                .andExpect(jsonPath("$.data.assessmentNotice").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("각 북마크 항목에 최신 상세 version의 잠정평가 안내를 반환한다")
    void returnsAssessmentNoticeFromLatestDetailSnapshot() throws Exception {
        insertDetailSnapshot(robotVacuum.getId(), 2, "PARTIAL", null, "이전 잠정평가", null);
        insertDetailSnapshot(robotVacuum.getId(), 3, "PARTIAL", null, "최신 잠정평가", null);
        insertDetailSnapshot(washer.getId(), 1, "NOT_COMPARABLE", "비교 근거 부족", "사용하지 않는 요약", null);

        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", washer.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(washer.getId()))
                .andExpect(jsonPath("$.data.items[0].assessmentNotice").value("비교 근거 부족"))
                .andExpect(jsonPath("$.data.items[1].id").value(robotVacuum.getId()))
                .andExpect(jsonPath("$.data.items[1].assessmentNotice").value("최신 잠정평가"))
                .andExpect(jsonPath("$.data.assessmentNotice").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("북마크 항목은 최신 분석 version의 종합점수를 반환한다")
    void returnsOverallScoreFromLatestAnalysisVersion() throws Exception {
        insertDetailSnapshot(robotVacuum.getId(), 2, "READY", null, null, "48.25");
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].overallScore").value(48.25));
    }

    @Test
    @Transactional
    @DisplayName("분석 미산출 점수 null과 측정값 0을 구분한다")
    void distinguishesMissingScoreFromMeasuredZero() throws Exception {
        insertDetailSnapshot(washer.getId(), 1, "READY", null, null, "0.00");
        Block pending = blockRepository.save(new Block(
                "분석 대기 블록", "아직 분석되지 않음", BusinessDivision.KITCHEN_SOLUTION,
                JsonNodeFactory.instance.arrayNode()));
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", washer.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", pending.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(pending.getId()))
                .andExpect(jsonPath("$.data.items[0].overallScore").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.data.items[1].id").value(washer.getId()))
                .andExpect(jsonPath("$.data.items[1].overallScore").value(0));
    }

    @Test
    @Transactional
    @DisplayName("이미 북마크된 블록을 재등록해도 200이고 중복 저장되지 않는다")
    void registeringTwiceIsIdempotent() throws Exception {
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + accessToken))
                .andExpect(jsonPath("$.data.totalCount").value(1));
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 블록을 등록하려 하면 404를 반환한다")
    void registeringUnknownBlockReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", 999_999L)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("BLOCK_001"));
    }

    @Test
    @Transactional
    @DisplayName("북마크 해제 후 목록 조회에서 사라진다")
    void unregisterRemovesFromList() throws Exception {
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken));

        mockMvc.perform(delete("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + accessToken))
                .andExpect(jsonPath("$.data.totalCount").value(0))
                .andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    @Transactional
    @DisplayName("북마크돼 있지 않은 블록을 해제해도 200을 반환한다")
    void unregisteringNonBookmarkedBlockSucceeds() throws Exception {
        mockMvc.perform(delete("/api/blocks/{blockId}/bookmark", washer.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @Transactional
    @DisplayName("존재하지 않는 blockId를 해제해도 200을 반환한다")
    void unregisteringUnknownBlockSucceeds() throws Exception {
        mockMvc.perform(delete("/api/blocks/{blockId}/bookmark", 999_999L)
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    @Transactional
    @DisplayName("목록은 최근 북마크한 순서(내림차순)로 반환된다")
    void returnsBookmarksInMostRecentlyBookmarkedOrder() throws Exception {
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", washer.getId())
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + accessToken))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.items[0].id").value(washer.getId()))
                .andExpect(jsonPath("$.data.items[1].id").value(robotVacuum.getId()));
    }

    @Test
    @Transactional
    @DisplayName("keyword로 title/summary/keywords 부분일치 검색이 된다")
    void searchesByKeywordAcrossTitleSummaryAndKeywords() throws Exception {
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + accessToken));
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", washer.getId())
                        .header("Authorization", "Bearer " + accessToken));

        // title 일치
        mockMvc.perform(get("/api/bookmarks").param("keyword", "로봇팔").header("Authorization", "Bearer " + accessToken))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(robotVacuum.getId()));

        // summary 일치
        mockMvc.perform(get("/api/bookmarks").param("keyword", "분리세탁").header("Authorization", "Bearer " + accessToken))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(washer.getId()));

        // keywords 배열 부분일치 + 대소문자 무시 (저장값은 소문자 "laundry")
        mockMvc.perform(get("/api/bookmarks").param("keyword", "LAUND").header("Authorization", "Bearer " + accessToken))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(washer.getId()));

        // 일치 없음
        mockMvc.perform(get("/api/bookmarks").param("keyword", "존재하지않는검색어").header("Authorization", "Bearer " + accessToken))
                .andExpect(jsonPath("$.data.totalCount").value(0));
    }

    @Test
    @Transactional
    @DisplayName("다른 사용자의 북마크는 서로 영향을 주지 않는다")
    void bookmarksAreIsolatedPerUser() throws Exception {
        long unique = System.nanoTime();
        User otherUser = userRepository.save(new User(
                "bookmark-other-" + unique, "다른 사용자", "bookmark-other-" + unique + "@example.com",
                BusinessDivision.LIVING_SOLUTION, passwordEncoder.encode("password")));
        String otherAccessToken = jwtProvider.createAccessToken(otherUser.getId());

        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId())
                        .header("Authorization", "Bearer " + otherAccessToken));

        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + accessToken))
                .andExpect(jsonPath("$.data.totalCount").value(0));
        mockMvc.perform(get("/api/bookmarks").header("Authorization", "Bearer " + otherAccessToken))
                .andExpect(jsonPath("$.data.totalCount").value(1));
    }

    @Test
    @DisplayName("토큰 없이 요청하면 세 API 모두 401을 반환한다")
    void rejectsAllThreeEndpointsWithoutToken() throws Exception {
        mockMvc.perform(post("/api/blocks/{blockId}/bookmark", robotVacuum.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
        mockMvc.perform(delete("/api/blocks/{blockId}/bookmark", robotVacuum.getId()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
        mockMvc.perform(get("/api/bookmarks"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    private void insertDetailSnapshot(Long blockId,
                                      int version,
                                      String status,
                                      String statusReason,
                                      String overallSummary,
                                      String overallScore) {
        Instant now = Instant.now();
        jdbcTemplate.update(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason,
                    overall_score, overall_summary,
                    customer_evidence_score, market_score, market_size_relative_score,
                    recent_growth_relative_score, forecast_growth_relative_score, fit_score,
                    competition_gap_score, lg_opportunity_score, technology_fit_score,
                    customer_channel_fit_score, portfolio_fit_score, gap_status,
                    historical_cagr_note, channels, related_products,
                    related_technologies, internal_checks, analyzed_at, created_at, updated_at
                ) values (?, ?, 'detail-v1', 'bookmark-test', ?, ?,
                    cast(? as numeric), ?,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 0.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 70.00 else null end,
                    case when ? = 'READY' then 'CONFIRMED' else null end,
                    '비교 가능한 과거 데이터 없음',
                    '[]'::jsonb, '[]'::jsonb, '[]'::jsonb,
                    case when ? = 'NOT_COMPARABLE'
                         then '{"competitorComparison":"INCOMPLETE"}'::jsonb
                         else '{}'::jsonb end,
                    ?, ?, ?)
                """,
                blockId,
                version,
                status,
                statusReason,
                overallScore,
                overallSummary,
                status, status, status, status, status, status, status, status, status, status, status, status,
                status,
                Timestamp.from(now),
                Timestamp.from(now),
                Timestamp.from(now));
    }
}
