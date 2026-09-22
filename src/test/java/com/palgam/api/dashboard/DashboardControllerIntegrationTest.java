package com.palgam.api.dashboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.security.JwtProvider;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, DashboardControllerIntegrationTest.JdbcTemplateConfiguration.class})
class DashboardControllerIntegrationTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BlockRepository blockRepository;

    private String accessToken;

    @BeforeEach
    void seedUser() {
        long unique = System.nanoTime();
        User user = userRepository.save(new User(
                "dashboard-test-" + unique, "테스트 사용자", "dashboard-test-" + unique + "@example.com",
                BusinessDivision.LIVING_SOLUTION, passwordEncoder.encode("password")));
        accessToken = jwtProvider.createAccessToken(user.getId());
    }

    private static LocalDate thisWeekMonday() {
        LocalDate today = LocalDate.now(KST);
        return today.minusDays(today.getDayOfWeek().getValue() - 1L);
    }

    /** 서비스와 동일한 라벨 계산(월 + 그 주의 월요일이 속한 n째주). */
    private static String weekLabel(LocalDate monday) {
        int weekOfMonth = ((monday.getDayOfMonth() - 1) / 7) + 1;
        return monday.getMonthValue() + "월 " + weekOfMonth + "째주";
    }

    private static String dayLabel(LocalDate day) {
        return day.getMonthValue() + "월 " + day.getDayOfMonth() + "일";
    }

    private void insertBlock(String title, String businessDivision, Instant createdAt) {
        jdbcTemplate.update(
                """
                insert into block (title, business_division, keywords, created_at, updated_at)
                values (?, ?, '[]'::jsonb, ?, ?)
                """,
                title, businessDivision, Timestamp.from(createdAt), Timestamp.from(createdAt));
    }

    private Block createBlockWithScore(String title, BusinessDivision businessDivision, BigDecimal score, Instant analyzedAt) {
        Block block = blockRepository.save(new Block(
                title, null, businessDivision, JsonNodeFactory.instance.arrayNode()));
        if (score != null) {
            insertSnapshotWithScore(block.getId(), 1, score, analyzedAt);
        }
        return block;
    }

    private void addAnalysisVersion(Block block, int version, BigDecimal score, Instant analyzedAt) {
        insertSnapshotWithScore(block.getId(), version, score, analyzedAt);
    }

    private void insertSnapshotWithScore(long blockId, int version, BigDecimal score, Instant analyzedAt) {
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
                    ?, ?, 'dashboard-test-v1', 'dashboard-dataset-v1', 'READY',
                    ?, 70.00,
                    70.00, 50.000000, 50.000000,
                    50.000000,
                    70.00, 50.000000, 0.00,
                    50.00, 50.00, 50.00,
                    'CONFIRMED', '대시보드 테스트 fixture',
                    '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb,
                    ?, ?, ?
                )
                """,
                blockId,
                version,
                score,
                Timestamp.from(analyzedAt),
                Timestamp.from(analyzedAt),
                Timestamp.from(analyzedAt));
    }

    private void createBlockWithKeywords(String title, String... keywords) {
        var keywordsNode = JsonNodeFactory.instance.arrayNode();
        for (String keyword : keywords) {
            keywordsNode.add(keyword);
        }
        blockRepository.save(new Block(title, null, BusinessDivision.LIVING_SOLUTION, keywordsNode));
    }

    @Test
    @Transactional
    @DisplayName("period=WEEKLY면 이번 주를 포함한 최근 4주를 오래된 것부터 반환하고, 창 밖의 Block은 집계 안 한다")
    void returnsWeeklyTrendsWithinWindow() throws Exception {
        LocalDate thisMonday = thisWeekMonday();
        Instant thisWeekInstant = thisMonday.atStartOfDay(KST).plusHours(1).toInstant();
        Instant threeWeeksAgoInstant = thisMonday.minusWeeks(3).atStartOfDay(KST).plusHours(1).toInstant();
        Instant outsideWindowInstant = thisMonday.minusWeeks(5).atStartOfDay(KST).plusHours(1).toInstant();

        insertBlock("이번 주 블록", "LIVING_SOLUTION", thisWeekInstant);
        insertBlock("3주 전 블록", "KITCHEN_SOLUTION", threeWeeksAgoInstant);
        insertBlock("창 밖 블록(5주 전)", "BUILTIN_COOKING", outsideWindowInstant);

        // BusinessDivision.values() 순서: LIVING_SOLUTION(0), KITCHEN_SOLUTION(1), BUILTIN_COOKING(2), COMPONENT_SOLUTION(3)
        mockMvc.perform(get("/api/dashboard/trends").param("period", "WEEKLY")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(4))
                .andExpect(jsonPath("$.data.items[0].period").value(weekLabel(thisMonday.minusWeeks(3))))
                .andExpect(jsonPath("$.data.items[3].period").value(weekLabel(thisMonday)))
                .andExpect(jsonPath("$.data.items[0].categories.length()").value(4))
                .andExpect(jsonPath("$.data.items[0].categories[1].businessDivision").value("KITCHEN_SOLUTION"))
                .andExpect(jsonPath("$.data.items[0].categories[1].count").value(1))
                .andExpect(jsonPath("$.data.items[3].categories[0].businessDivision").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.items[3].categories[0].count").value(1))
                .andExpect(jsonPath("$.data.items[0].categories[2].businessDivision").value("BUILTIN_COOKING"))
                .andExpect(jsonPath("$.data.items[0].categories[2].count").value(0))
                .andExpect(jsonPath("$.data.items[3].categories[3].count").value(0));
    }

    @Test
    @Transactional
    @DisplayName("period=DAILY면 오늘을 포함한 최근 7일을 오래된 것부터 반환하고, 창 밖의 Block은 집계 안 한다")
    void returnsDailyTrendsWithinWindow() throws Exception {
        LocalDate today = LocalDate.now(KST);
        Instant todayInstant = today.atStartOfDay(KST).plusHours(1).toInstant();
        Instant sixDaysAgoInstant = today.minusDays(6).atStartOfDay(KST).plusHours(1).toInstant();
        Instant outsideWindowInstant = today.minusDays(8).atStartOfDay(KST).plusHours(1).toInstant();

        insertBlock("오늘 블록", "COMPONENT_SOLUTION", todayInstant);
        insertBlock("6일 전 블록", "LIVING_SOLUTION", sixDaysAgoInstant);
        insertBlock("창 밖 블록(8일 전)", "BUILTIN_COOKING", outsideWindowInstant);

        // BusinessDivision.values() 순서: LIVING_SOLUTION(0), KITCHEN_SOLUTION(1), BUILTIN_COOKING(2), COMPONENT_SOLUTION(3)
        mockMvc.perform(get("/api/dashboard/trends").param("period", "DAILY")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(7))
                .andExpect(jsonPath("$.data.items[0].period").value(dayLabel(today.minusDays(6))))
                .andExpect(jsonPath("$.data.items[6].period").value(dayLabel(today)))
                .andExpect(jsonPath("$.data.items[0].categories[0].businessDivision").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.items[0].categories[0].count").value(1))
                .andExpect(jsonPath("$.data.items[6].categories[3].businessDivision").value("COMPONENT_SOLUTION"))
                .andExpect(jsonPath("$.data.items[6].categories[3].count").value(1))
                .andExpect(jsonPath("$.data.items[0].categories[2].businessDivision").value("BUILTIN_COOKING"))
                .andExpect(jsonPath("$.data.items[0].categories[2].count").value(0));
    }

    @Test
    @Transactional
    @DisplayName("period을 생략하면 WEEKLY로 동작한다(4개 구간)")
    void defaultsToWeeklyWhenPeriodOmitted() throws Exception {
        mockMvc.perform(get("/api/dashboard/trends").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(4));
    }

    @Test
    @Transactional
    @DisplayName("정의되지 않은 period 값은 400을 반환한다")
    void rejectsUnknownPeriod() throws Exception {
        mockMvc.perform(get("/api/dashboard/trends").param("period", "MONTHLY")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("토큰 없이 요청하면 401을 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/dashboard/trends"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("businessScope=MY_DIVISION이면 요청자 소속 사업부의 시드만 점수 내림차순 상위 4개를 반환한다")
    void returnsTopFourForMyDivisionOnly() throws Exception {
        Instant now = Instant.now();
        createBlockWithScore("내 사업부 1위", BusinessDivision.LIVING_SOLUTION, new BigDecimal("96.00"), now);
        createBlockWithScore("내 사업부 2위", BusinessDivision.LIVING_SOLUTION, new BigDecimal("93.00"), now);
        createBlockWithScore("내 사업부 3위", BusinessDivision.LIVING_SOLUTION, new BigDecimal("72.00"), now);
        createBlockWithScore("내 사업부 4위", BusinessDivision.LIVING_SOLUTION, new BigDecimal("61.00"), now);
        createBlockWithScore("내 사업부 5위(짤림)", BusinessDivision.LIVING_SOLUTION, new BigDecimal("50.00"), now);
        createBlockWithScore("다른 사업부 최고점(제외돼야함)", BusinessDivision.KITCHEN_SOLUTION, new BigDecimal("99.00"), now);

        mockMvc.perform(get("/api/dashboard/top-signals").param("businessScope", "MY_DIVISION")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(4))
                .andExpect(jsonPath("$.data.items[0].rank").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("내 사업부 1위"))
                .andExpect(jsonPath("$.data.items[0].overallScore").value(96.00))
                .andExpect(jsonPath("$.data.items[0].businessDivision").value("LIVING_SOLUTION"))
                .andExpect(jsonPath("$.data.items[0].relationType").doesNotExist())
                .andExpect(jsonPath("$.data.items[3].rank").value(4))
                .andExpect(jsonPath("$.data.items[3].title").value("내 사업부 4위"));
    }

    @Test
    @Transactional
    @DisplayName("businessScope=ALL이면 전체 사업부를 대상으로 상위 4개를 반환한다")
    void returnsTopFourAcrossAllDivisionsWhenScopeIsAll() throws Exception {
        Instant now = Instant.now();
        createBlockWithScore("내 사업부", BusinessDivision.LIVING_SOLUTION, new BigDecimal("80.00"), now);
        createBlockWithScore("다른 사업부 최고점", BusinessDivision.KITCHEN_SOLUTION, new BigDecimal("99.00"), now);

        mockMvc.perform(get("/api/dashboard/top-signals").param("businessScope", "ALL")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].title").value("다른 사업부 최고점"))
                .andExpect(jsonPath("$.data.items[0].overallScore").value(99.00))
                .andExpect(jsonPath("$.data.items[0].businessDivision").value("KITCHEN_SOLUTION"));
    }

    @Test
    @Transactional
    @DisplayName("businessScope를 생략하면 MY_DIVISION으로 동작한다")
    void defaultsToMyDivisionWhenBusinessScopeOmitted() throws Exception {
        Instant now = Instant.now();
        createBlockWithScore("다른 사업부 최고점(기본값이면 제외)", BusinessDivision.KITCHEN_SOLUTION, new BigDecimal("99.00"), now);
        createBlockWithScore("내 사업부", BusinessDivision.LIVING_SOLUTION, new BigDecimal("50.00"), now);

        mockMvc.perform(get("/api/dashboard/top-signals").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].title").value("내 사업부"));
    }

    @Test
    @Transactional
    @DisplayName("최신 overallScore가 없는 Block은 순위에 포함되지 않는다")
    void excludesBlocksWithoutOverallScore() throws Exception {
        createBlockWithScore("점수 없는 블록", BusinessDivision.LIVING_SOLUTION, null, Instant.now());

        mockMvc.perform(get("/api/dashboard/top-signals").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    @Transactional
    @DisplayName("scoreChange는 정확히 7일 전 시점 기준 최신 점수와의 차이이고, "
            + "그 시점에 이력이 없거나 7일이 안 지났으면 null이다")
    void computesScoreChangeAgainstExactlySevenDaysAgo() throws Exception {
        Instant now = Instant.now();

        // A: 10일 전 점수(70) -> 오늘 점수(96). 7일 전 시점엔 10일 전 버전이 "그때까지의 최신"이다.
        Block blockA = createBlockWithScore("7일 이상 지난 이력 있음", BusinessDivision.LIVING_SOLUTION,
                new BigDecimal("70.00"), now.minus(10, ChronoUnit.DAYS));
        addAnalysisVersion(blockA, 2, new BigDecimal("96.00"), now);

        // B: 분석 이력이 오늘 하나뿐 -> 7일 전 시점엔 이력이 전혀 없다.
        createBlockWithScore("이력 없음", BusinessDivision.LIVING_SOLUTION, new BigDecimal("93.00"), now);

        // C: 6일 전 버전(88) -> 오늘(90). 6일 전은 아직 7일이 안 지나서 "7일 전 시점 기준"으로 안 잡힌다.
        Block blockC = createBlockWithScore("6일 전 이력만 있음(7일 안 됨)", BusinessDivision.LIVING_SOLUTION,
                new BigDecimal("88.00"), now.minus(6, ChronoUnit.DAYS));
        addAnalysisVersion(blockC, 2, new BigDecimal("90.00"), now);

        mockMvc.perform(get("/api/dashboard/top-signals").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].title").value("7일 이상 지난 이력 있음"))
                .andExpect(jsonPath("$.data.items[0].overallScore").value(96.00))
                .andExpect(jsonPath("$.data.items[0].scoreChange").value(26.00))
                .andExpect(jsonPath("$.data.items[1].title").value("이력 없음"))
                .andExpect(jsonPath("$.data.items[1].scoreChange").doesNotExist())
                .andExpect(jsonPath("$.data.items[2].title").value("6일 전 이력만 있음(7일 안 됨)"))
                .andExpect(jsonPath("$.data.items[2].scoreChange").doesNotExist());
    }

    @Test
    @Transactional
    @DisplayName("정의되지 않은 businessScope 값은 400을 반환한다")
    void rejectsUnknownBusinessScope() throws Exception {
        mockMvc.perform(get("/api/dashboard/top-signals").param("businessScope", "TEAM")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("토큰 없이 주목할 시드 순위를 요청하면 401을 반환한다")
    void rejectsTopSignalsWithoutToken() throws Exception {
        mockMvc.perform(get("/api/dashboard/top-signals"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("전체 Block의 keywords 등장 횟수를 내림차순으로 집계해 순위를 매긴다")
    void ranksKeywordsByOccurrenceCountDescending() throws Exception {
        createBlockWithKeywords("블록1", "로봇청소기", "가전");
        createBlockWithKeywords("블록2", "로봇청소기", "가전");
        createBlockWithKeywords("블록3", "로봇청소기");

        mockMvc.perform(get("/api/dashboard/rankings").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].rank").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("로봇청소기"))
                .andExpect(jsonPath("$.data.items[0].count").value(3))
                .andExpect(jsonPath("$.data.items[1].rank").value(2))
                .andExpect(jsonPath("$.data.items[1].name").value("가전"))
                .andExpect(jsonPath("$.data.items[1].count").value(2));
    }

    @Test
    @Transactional
    @DisplayName("등장 횟수가 같으면 가나다순으로 순위를 고정한다")
    void breaksTiesAlphabeticallyWhenCountsAreEqual() throws Exception {
        createBlockWithKeywords("블록1", "다라키워드");
        createBlockWithKeywords("블록2", "가나키워드");
        createBlockWithKeywords("블록3", "나다키워드");

        mockMvc.perform(get("/api/dashboard/rankings").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].name").value("가나키워드"))
                .andExpect(jsonPath("$.data.items[1].name").value("나다키워드"))
                .andExpect(jsonPath("$.data.items[2].name").value("다라키워드"));
    }

    @Test
    @Transactional
    @DisplayName("서로 다른 키워드가 8개 미만이면 있는 만큼만 반환한다")
    void returnsFewerThanEightWhenNotEnoughDistinctKeywords() throws Exception {
        createBlockWithKeywords("블록1", "유일키워드A");
        createBlockWithKeywords("블록2", "유일키워드B");

        mockMvc.perform(get("/api/dashboard/rankings").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2));
    }

    @Test
    @DisplayName("토큰 없이 주요 키워드 순위를 요청하면 401을 반환한다")
    void rejectsRankingsWithoutToken() throws Exception {
        mockMvc.perform(get("/api/dashboard/rankings"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class JdbcTemplateConfiguration {

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }
    }
}
