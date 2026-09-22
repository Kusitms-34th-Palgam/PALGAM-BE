package com.palgam.api.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.palgam.TestcontainersConfiguration;
import com.palgam.api.user.dto.RecentSignalResponse;
import com.palgam.domain.analysis.BlockAnalysis;
import com.palgam.domain.analysis.BlockAnalysisRepository;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.Bookmark;
import com.palgam.domain.user.BookmarkRepository;
import com.palgam.domain.user.RecentBlockView;
import com.palgam.domain.user.RecentBlockViewRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.common.ApiResponse;
import com.palgam.global.security.JwtProvider;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class UserControllerIntegrationTest {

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
    private BookmarkRepository bookmarkRepository;

    @Autowired
    private RecentBlockViewRepository recentBlockViewRepository;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User seededUser;

    @BeforeEach
    void seedUser() {
        long uniqueSuffix = System.nanoTime();
        seededUser = userRepository.save(new User(
                "user-me-test-" + uniqueSuffix, "테스트 사용자", "user-me-test-" + uniqueSuffix + "@example.com",
                BusinessDivision.LIVING_SOLUTION, passwordEncoder.encode("password")));
    }

    @Test
    @Transactional
    @DisplayName("유효한 accessToken으로 요청하면 본인 정보를 반환한다")
    void returnsOwnInfoWithValidToken() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(seededUser.getId()))
                .andExpect(jsonPath("$.data.lgUserId").value(seededUser.getLgUserId()))
                .andExpect(jsonPath("$.data.name").value("테스트 사용자"))
                .andExpect(jsonPath("$.data.email").value(seededUser.getEmail()))
                .andExpect(jsonPath("$.data.businessDivision").value("LIVING_SOLUTION"));
    }

    @Test
    @Transactional
    @DisplayName("토큰 없이 요청하면 401을 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("accessToken은 유효하나 유저가 없으면 404를 반환한다")
    void returnsNotFoundWhenUserDeleted() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());
        userRepository.deleteById(seededUser.getId());

        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("COMMON_004"));
    }

    @Test
    @Transactional
    @DisplayName("유효한 accessToken으로 소속 사업부를 변경하면 변경된 값을 반환한다")
    void updatesDepartmentWithValidToken() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(patch("/api/users/me/department")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessDivision\":\"LIVING_SOLUTION\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.businessDivision").value("LIVING_SOLUTION"));

        User reloaded = userRepository.findById(seededUser.getId()).orElseThrow();
        assertThat(reloaded.getBusinessDivision()).isEqualTo(BusinessDivision.LIVING_SOLUTION);
    }

    @Test
    @Transactional
    @DisplayName("토큰 없이 소속 사업부 변경을 요청하면 401을 반환한다")
    void rejectsDepartmentUpdateWithoutToken() throws Exception {
        mockMvc.perform(patch("/api/users/me/department")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessDivision\":\"LIVING_SOLUTION\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("businessDivision이 정의된 코드가 아니면 400을 반환한다")
    void rejectsUnknownDepartment() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(patch("/api/users/me/department")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"businessDivision\":\"NOT_A_DIVISION\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_002"));
    }

    @Test
    @Transactional
    @DisplayName("businessDivision이 없으면 400을 반환한다")
    void rejectsMissingDepartment() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(patch("/api/users/me/department")
                        .header("Authorization", "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"));
    }

    @Test
    @Transactional
    @DisplayName("최근 본 블록을 viewedAt 내림차순으로 반환하고, 분석 없는 블록은 overallScore가 null이다")
    void returnsRecentSignalsInViewedAtDescOrder() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());
        Instant now = Instant.now();

        Block analyzed = blockRepository.save(new Block(
                "분석 있는 블록", "요약", BusinessDivision.LIVING_SOLUTION,
                JsonNodeFactory.instance.arrayNode().add("robot_vacuum")));
        insertReadySnapshot(analyzed.getId(), 1, "42.50");
        bookmarkRepository.save(new Bookmark(seededUser, analyzed));

        Block unanalyzed = blockRepository.save(new Block(
                "분석 없는 블록", "요약", BusinessDivision.KITCHEN_SOLUTION,
                JsonNodeFactory.instance.arrayNode()));

        recentBlockViewRepository.save(new RecentBlockView(seededUser, unanalyzed, now.minus(1, ChronoUnit.HOURS)));
        recentBlockViewRepository.save(new RecentBlockView(seededUser, analyzed, now));

        mockMvc.perform(get("/api/users/me/recent-signals").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].blockId").value(analyzed.getId()))
                .andExpect(jsonPath("$.data[0].overallScore").value(42.5))
                .andExpect(jsonPath("$.data[0].businessDivision").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data[0].relationType").doesNotExist())
                .andExpect(jsonPath("$.data[0].keywords[0]").value("robot_vacuum"))
                .andExpect(jsonPath("$.data[0].isBookmarked").value(true))
                .andExpect(jsonPath("$.data[1].blockId").value(unanalyzed.getId()))
                .andExpect(jsonPath("$.data[1].overallScore").doesNotExist())
                .andExpect(jsonPath("$.data[1].businessDivision").value("KITCHEN_SOLUTION"))
                .andExpect(jsonPath("$.data[1].relationType").doesNotExist())
                .andExpect(jsonPath("$.data[1].isBookmarked").value(false));
    }

    @Test
    @Transactional
    @DisplayName("조회 기록이 21개 이상이어도 최신 20개까지만 반환한다")
    void limitsRecentSignalsToTwenty() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());
        Instant now = Instant.now();

        Block oldest = blockRepository.save(new Block(
                "가장 오래된 블록", null, BusinessDivision.LIVING_SOLUTION, JsonNodeFactory.instance.arrayNode()));
        recentBlockViewRepository.save(new RecentBlockView(seededUser, oldest, now.minus(30, ChronoUnit.HOURS)));

        for (int i = 0; i < 20; i++) {
            Block block = blockRepository.save(new Block(
                    "블록 " + i, null, BusinessDivision.LIVING_SOLUTION, JsonNodeFactory.instance.arrayNode()));
            recentBlockViewRepository.save(new RecentBlockView(seededUser, block, now.minus(i, ChronoUnit.HOURS)));
        }

        String responseBody = mockMvc.perform(
                        get("/api/users/me/recent-signals").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(20))
                .andReturn().getResponse().getContentAsString();

        List<RecentSignalResponse> signals = objectMapper.readValue(
                        responseBody, new TypeReference<ApiResponse<List<RecentSignalResponse>>>() {
                        })
                .data();
        assertThat(signals).extracting(RecentSignalResponse::blockId).doesNotContain(oldest.getId());
    }

    @Test
    @Transactional
    @DisplayName("다른 사용자의 북마크는 isBookmarked에 반영되지 않는다")
    void doesNotReflectOtherUsersBookmark() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());
        User otherUser = userRepository.save(new User(
                "other-user-" + System.nanoTime(), "다른 사용자", null, null,
                passwordEncoder.encode("password")));

        Block block = blockRepository.save(new Block(
                "공용 블록", null, BusinessDivision.LIVING_SOLUTION, JsonNodeFactory.instance.arrayNode()));
        bookmarkRepository.save(new Bookmark(otherUser, block));
        recentBlockViewRepository.save(new RecentBlockView(seededUser, block, Instant.now()));

        mockMvc.perform(get("/api/users/me/recent-signals").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].isBookmarked").value(false));
    }

    @Test
    @DisplayName("토큰 없이 최근 본 목록을 요청하면 401을 반환한다")
    void rejectsRecentSignalsWithoutToken() throws Exception {
        mockMvc.perform(get("/api/users/me/recent-signals"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("businessDivision으로 필터링하면 그 사업부 블록만 최신 순으로 반환한다")
    void filtersRecentSignalsByBusinessDivision() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());
        Instant now = Instant.now();

        Block living = blockRepository.save(new Block(
                "리빙 블록", null, BusinessDivision.LIVING_SOLUTION, JsonNodeFactory.instance.arrayNode()));
        Block kitchen = blockRepository.save(new Block(
                "키친 블록", null, BusinessDivision.KITCHEN_SOLUTION, JsonNodeFactory.instance.arrayNode()));
        recentBlockViewRepository.save(new RecentBlockView(seededUser, living, now.minus(1, ChronoUnit.HOURS)));
        recentBlockViewRepository.save(new RecentBlockView(seededUser, kitchen, now));

        mockMvc.perform(get("/api/users/me/recent-signals")
                        .header("Authorization", "Bearer " + accessToken)
                        .param("businessDivision", "LIVING_SOLUTION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].blockId").value(living.getId()));
    }

    @Test
    @Transactional
    @DisplayName("필터링된 사업부 기록이 21개 이상이어도 그 안에서 최신 20개까지만 반환한다")
    void limitsFilteredRecentSignalsToTwenty() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());
        Instant now = Instant.now();

        Block oldestLiving = blockRepository.save(new Block(
                "가장 오래된 리빙 블록", null, BusinessDivision.LIVING_SOLUTION,
                JsonNodeFactory.instance.arrayNode()));
        recentBlockViewRepository.save(
                new RecentBlockView(seededUser, oldestLiving, now.minus(30, ChronoUnit.HOURS)));

        for (int i = 0; i < 20; i++) {
            Block block = blockRepository.save(new Block(
                    "리빙 블록 " + i, null, BusinessDivision.LIVING_SOLUTION,
                    JsonNodeFactory.instance.arrayNode()));
            recentBlockViewRepository.save(new RecentBlockView(seededUser, block, now.minus(i, ChronoUnit.HOURS)));
        }
        // 다른 사업부 블록은 가장 최근이어도 필터링에 안 걸려야 한다
        Block kitchen = blockRepository.save(new Block(
                "키친 블록", null, BusinessDivision.KITCHEN_SOLUTION, JsonNodeFactory.instance.arrayNode()));
        recentBlockViewRepository.save(new RecentBlockView(seededUser, kitchen, now.plus(1, ChronoUnit.HOURS)));

        String responseBody = mockMvc.perform(get("/api/users/me/recent-signals")
                        .header("Authorization", "Bearer " + accessToken)
                        .param("businessDivision", "LIVING_SOLUTION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(20))
                .andReturn().getResponse().getContentAsString();

        List<RecentSignalResponse> signals = objectMapper.readValue(
                        responseBody, new TypeReference<ApiResponse<List<RecentSignalResponse>>>() {
                        })
                .data();
        assertThat(signals).extracting(RecentSignalResponse::blockId)
                .doesNotContain(oldestLiving.getId(), kitchen.getId());
    }

    @Test
    @Transactional
    @DisplayName("businessDivision이 정의된 코드가 아니면 400을 반환한다")
    void rejectsUnknownBusinessDivisionOnRecentSignals() throws Exception {
        String accessToken = jwtProvider.createAccessToken(seededUser.getId());

        mockMvc.perform(get("/api/users/me/recent-signals")
                        .header("Authorization", "Bearer " + accessToken)
                        .param("businessDivision", "NOT_A_DIVISION"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"));
    }

    private void insertReadySnapshot(Long blockId, int version, String overallScore) {
        Instant now = Instant.now();
        jdbcTemplate.update(
                """
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status,
                    overall_score, overall_summary, customer_evidence_score, market_score,
                    market_size_relative_score, recent_growth_relative_score,
                    forecast_growth_relative_score, lg_opportunity_score, gap_status, historical_cagr_note,
                    channels, related_products, related_technologies, internal_checks,
                    analyzed_at, created_at, updated_at
                ) values (
                    ?, ?, 'detail-v1', 'user-test', 'READY', cast(? as numeric),
                    '종합 요약', 70.00, 70.00, 70.00, 70.00, 70.00, 70.00, 'CONFIRMED',
                    '비교 가능한 과거 데이터 없음', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb,
                    '{}'::jsonb, ?, ?, ?
                )
                """,
                blockId, version, overallScore, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
    }
}
