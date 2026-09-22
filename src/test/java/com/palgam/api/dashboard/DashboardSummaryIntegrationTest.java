package com.palgam.api.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.trend.WeeklyInsight;
import com.palgam.domain.trend.WeeklyInsightRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.ai.ClaudeHaikuClient;
import com.palgam.global.security.JwtProvider;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, DashboardSummaryIntegrationTest.JdbcTemplateConfiguration.class})
class DashboardSummaryIntegrationTest {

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
    private WeeklyInsightRepository weeklyInsightRepository;

    @MockitoBean
    private ClaudeHaikuClient claudeHaikuClient;

    private User seededUser;
    private String accessToken;

    @BeforeEach
    void seedUser() {
        long unique = System.nanoTime();
        seededUser = userRepository.save(new User(
                "dashboard-summary-test-" + unique, "테스트 사용자", "dashboard-summary-test-" + unique + "@example.com",
                BusinessDivision.LIVING_SOLUTION, passwordEncoder.encode("password")));
        accessToken = jwtProvider.createAccessToken(seededUser.getId());
    }

    private static LocalDate thisWeekMonday() {
        LocalDate today = LocalDate.now(KST);
        return today.minusDays(today.getDayOfWeek().getValue() - 1L);
    }

    private static Instant toInstant(LocalDate date) {
        return date.atStartOfDay(KST).toInstant();
    }

    private void setLastVisitedAt(Instant lastVisitedAt) {
        // JPA로 저장한 seededUser를 raw SQL로 갱신하면 영속성 컨텍스트 1차 캐시가 갱신을
        // 모른 채 남아, 서비스가 읽는 user.getLastVisitedAt()이 stale해진다. 그래서
        // 엔티티 메서드 + save()로 같은 영속성 컨텍스트 안에서 일관되게 갱신한다.
        seededUser.updateLastVisitedAt(lastVisitedAt);
        userRepository.save(seededUser);
    }

    private void insertBlockAt(String title, Instant createdAt) {
        jdbcTemplate.update(
                """
                insert into block (title, business_division, keywords, created_at, updated_at)
                values (?, 'LIVING_SOLUTION', '[]'::jsonb, ?, ?)
                """,
                title, Timestamp.from(createdAt), Timestamp.from(createdAt));
    }

    private Long blockIdByTitle(String title) {
        return jdbcTemplate.queryForObject("select id from block where title = ?", Long.class, title);
    }

    private void addAnalysis(String blockTitle, int version, BigDecimal score, Instant analyzedAt) {
        Long blockId = blockIdByTitle(blockTitle);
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
                    ?, ?, 'dashboard-summary-test-v1', 'dashboard-dataset-v1', 'READY',
                    ?, 70.00,
                    70.00, 50.000000, 50.000000,
                    50.000000,
                    70.00, 50.000000, 0.00,
                    50.00, 50.00, 50.00,
                    'CONFIRMED', '대시보드 요약 테스트 fixture',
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

    @Test
    @Transactional
    @DisplayName("방문 이후 신규 시드 수, 주간 카운트·증감, 점수 분포를 정확히 계산하고 방문 시각을 갱신한다")
    void computesSummaryCountsCorrectly() throws Exception {
        LocalDate thisWeekStart = thisWeekMonday();
        LocalDate lastWeekStart = thisWeekStart.minusWeeks(1);
        LocalDate twoWeeksAgoStart = thisWeekStart.minusWeeks(2);
        Instant tw = toInstant(thisWeekStart);
        Instant lw = toInstant(lastWeekStart);
        Instant twa = toInstant(twoWeeksAgoStart);
        Instant oldTimestamp = tw.minusSeconds(60L * 24 * 3600);
        // "지금/최신"을 표현할 때 tw + 고정 오프셋을 쓰면, 테스트가 월요일 KST 자정 직후
        // 그 오프셋 이내에 실행될 경우 실제 now보다 미래 시각이 되어 서비스가 "아직 없는
        // 분석"으로 취급해버린다. 그래서 실제 벽시계 시각(now, 항상 tw 이후·서비스 호출
        // 이전)을 캡처해서 쓴다.
        Instant now = Instant.now();

        setLastVisitedAt(lw);

        // newSeedCountSinceLastVisit(=3)/newSignalCount 용 — 분석 없는 순수 "생성 시각" 블록
        insertBlockAt("오래된블록", tw.minusSeconds(20L * 24 * 3600));
        insertBlockAt("지난주신규", lw.plusSeconds(3600));
        insertBlockAt("이번주신규1", now);
        insertBlockAt("이번주신규2", now);

        // 급상승: 지금(55) > 지난주월요일 시점(25) -> 이번 주 카운트. 2주전(15)<->이번주월(35)도 상승이라 지난주도 카운트(순변화 0 기여)
        insertBlockAt("급상승블록", oldTimestamp);
        addAnalysis("급상승블록", 1, new BigDecimal("15.00"), twa.minusSeconds(3 * 24 * 3600L));
        addAnalysis("급상승블록", 2, new BigDecimal("25.00"), lw.minusSeconds(24 * 3600L));
        addAnalysis("급상승블록", 3, new BigDecimal("35.00"), tw.minusSeconds(24 * 3600L));
        addAnalysis("급상승블록", 4, new BigDecimal("55.00"), now);

        // 이번주만 급상승: 지금(80)>지난주월(50) 이번주 카운트, 이번주월(45)<2주전(60)이라 지난주는 미카운트 -> 순변화 +1
        insertBlockAt("이번주만급상승블록", oldTimestamp);
        addAnalysis("이번주만급상승블록", 1, new BigDecimal("60.00"), twa.minusSeconds(2 * 24 * 3600L));
        addAnalysis("이번주만급상승블록", 2, new BigDecimal("50.00"), lw.minusSeconds(2 * 24 * 3600L));
        addAnalysis("이번주만급상승블록", 3, new BigDecimal("45.00"), tw.minusSeconds(2 * 24 * 3600L));
        addAnalysis("이번주만급상승블록", 4, new BigDecimal("80.00"), now);

        // 급상승 아님: 지금(70) < 지난주월(80)
        insertBlockAt("급상승아님블록", oldTimestamp);
        addAnalysis("급상승아님블록", 1, new BigDecimal("80.00"), lw.minusSeconds(24 * 3600L));
        addAnalysis("급상승아님블록", 2, new BigDecimal("70.00"), now);

        // 신규라 비교대상없음: 이번주 월요일 이후에만 분석이 있어 급상승 비교에서 제외. 고득점(90)에는 포함.
        insertBlockAt("신규블록", oldTimestamp);
        addAnalysis("신규블록", 1, new BigDecimal("90.00"), now);

        // 점수 분포/고득점 경계용
        insertBlockAt("저득점블록", oldTimestamp);
        addAnalysis("저득점블록", 1, new BigDecimal("10.00"), now);
        insertBlockAt("영점블록", oldTimestamp);
        addAnalysis("영점블록", 1, new BigDecimal("0.00"), now);
        insertBlockAt("34점블록", oldTimestamp);
        addAnalysis("34점블록", 1, new BigDecimal("34.00"), now);
        insertBlockAt("46점블록", oldTimestamp);
        addAnalysis("46점블록", 1, new BigDecimal("46.00"), now);
        insertBlockAt("무점수블록", oldTimestamp);

        String body = mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.userName").value("테스트 사용자"))
                .andExpect(jsonPath("$.data.newSeedCountSinceLastVisit").value(3))
                .andExpect(jsonPath("$.data.newSignalCount.count").value(2))
                .andExpect(jsonPath("$.data.newSignalCount.weekOverWeekChange").value(1))
                .andExpect(jsonPath("$.data.risingSignalCount.count").value(2))
                .andExpect(jsonPath("$.data.risingSignalCount.weekOverWeekChange").value(1))
                .andExpect(jsonPath("$.data.highScoreSignalCount.count").value(5))
                .andExpect(jsonPath("$.data.highScoreSignalCount.weekOverWeekChange").value(4))
                .andExpect(jsonPath("$.data.weeklyTrendSummary").doesNotExist())
                .andExpect(jsonPath("$.data.scoreDistribution.length()").value(5))
                .andExpect(jsonPath("$.data.scoreDistribution[0].tier").value(1))
                .andExpect(jsonPath("$.data.scoreDistribution[0].count").value(1))
                .andExpect(jsonPath("$.data.scoreDistribution[1].count").value(1))
                .andExpect(jsonPath("$.data.scoreDistribution[2].count").value(0))
                .andExpect(jsonPath("$.data.scoreDistribution[3].count").value(1))
                .andExpect(jsonPath("$.data.scoreDistribution[4].count").value(5))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).isNotBlank();

        User reloaded = userRepository.findById(seededUser.getId()).orElseThrow();
        assertThat(reloaded.getLastVisitedAt()).isAfter(tw);

        // 방문 시각이 방금 갱신됐으니, 새 방문 없이 다시 호출하면 신규 시드 수는 0이어야 한다
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.newSeedCountSinceLastVisit").value(0));
    }

    @Test
    @Transactional
    @DisplayName("고득점 Block이 없으면 weeklyTrendSummary는 null이고 Claude를 호출하지 않는다")
    void returnsNullWeeklyTrendSummaryWhenNoHighScoreBlocks() throws Exception {
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weeklyTrendSummary").doesNotExist());

        verify(claudeHaikuClient, times(0)).generateText(anyString());
    }

    @Test
    @Transactional
    @DisplayName("주간 동향 요약을 생성해 저장하고, 같은 주 재요청은 캐시를 재사용한다")
    void generatesAndCachesWeeklyTrendSummary() throws Exception {
        Instant now = Instant.now();
        insertBlockAt("고득점블록", now);
        addAnalysis("고득점블록", 1, new BigDecimal("90.00"), now);
        when(claudeHaikuClient.generateText(anyString())).thenReturn("이번 주는 고득점 시드가 늘었다.");

        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weeklyTrendSummary").value("이번 주는 고득점 시드가 늘었다."));

        LocalDate thisWeekStart = thisWeekMonday();
        WeeklyInsight saved = weeklyInsightRepository.findByBusinessDivisionIsNullAndWeekStart(thisWeekStart)
                .orElseThrow();
        assertThat(saved.getContent()).isEqualTo("이번 주는 고득점 시드가 늘었다.");

        // 같은 주 재요청 -> 캐시된 값을 그대로 쓰고 Claude는 다시 호출하지 않는다
        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weeklyTrendSummary").value("이번 주는 고득점 시드가 늘었다."));

        verify(claudeHaikuClient, times(1)).generateText(anyString());
    }

    @Test
    @DisplayName("토큰 없이 요청하면 401을 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/dashboard/summary"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }

    @Test
    @Transactional
    @DisplayName("accessToken은 유효하나 유저가 없으면 404를 반환한다")
    void returnsNotFoundWhenUserDeleted() throws Exception {
        userRepository.deleteById(seededUser.getId());

        mockMvc.perform(get("/api/dashboard/summary").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("COMMON_004"));
    }

    @TestConfiguration
    static class JdbcTemplateConfiguration {

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }
    }
}
