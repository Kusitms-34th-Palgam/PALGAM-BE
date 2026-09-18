package com.palgam.api.dashboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.palgam.TestcontainersConfiguration;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.security.JwtProvider;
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

    private void insertBlock(String title, String relationType, Instant createdAt) {
        jdbcTemplate.update(
                """
                insert into block (title, business_division, relation_type, keywords, created_at, updated_at)
                values (?, 'LIVING_SOLUTION', ?, '[]'::jsonb, ?, ?)
                """,
                title, relationType, Timestamp.from(createdAt), Timestamp.from(createdAt));
    }

    @Test
    @Transactional
    @DisplayName("period=WEEKLY면 이번 주를 포함한 최근 4주를 오래된 것부터 반환하고, 창 밖의 Block은 집계 안 한다")
    void returnsWeeklyTrendsWithinWindow() throws Exception {
        LocalDate thisMonday = thisWeekMonday();
        Instant thisWeekInstant = thisMonday.atStartOfDay(KST).plusHours(1).toInstant();
        Instant threeWeeksAgoInstant = thisMonday.minusWeeks(3).atStartOfDay(KST).plusHours(1).toInstant();
        Instant outsideWindowInstant = thisMonday.minusWeeks(5).atStartOfDay(KST).plusHours(1).toInstant();

        insertBlock("이번 주 블록", "FUTURE", thisWeekInstant);
        insertBlock("3주 전 블록", "INNOVATION", threeWeeksAgoInstant);
        insertBlock("창 밖 블록(5주 전)", "STABLE", outsideWindowInstant);

        // RelationType.values() 순서: FUTURE(0), INNOVATION(1), STABLE(2), EXPANSION(3)
        mockMvc.perform(get("/api/dashboard/trends").param("period", "WEEKLY")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(4))
                .andExpect(jsonPath("$.data.items[0].period").value(weekLabel(thisMonday.minusWeeks(3))))
                .andExpect(jsonPath("$.data.items[3].period").value(weekLabel(thisMonday)))
                .andExpect(jsonPath("$.data.items[0].categories.length()").value(4))
                .andExpect(jsonPath("$.data.items[0].categories[1].relationType").value("INNOVATION"))
                .andExpect(jsonPath("$.data.items[0].categories[1].count").value(1))
                .andExpect(jsonPath("$.data.items[3].categories[0].relationType").value("FUTURE"))
                .andExpect(jsonPath("$.data.items[3].categories[0].count").value(1))
                .andExpect(jsonPath("$.data.items[0].categories[2].count").value(0))
                .andExpect(jsonPath("$.data.items[3].categories[2].count").value(0));
    }

    @Test
    @Transactional
    @DisplayName("period=DAILY면 오늘을 포함한 최근 7일을 오래된 것부터 반환하고, 창 밖의 Block은 집계 안 한다")
    void returnsDailyTrendsWithinWindow() throws Exception {
        LocalDate today = LocalDate.now(KST);
        Instant todayInstant = today.atStartOfDay(KST).plusHours(1).toInstant();
        Instant sixDaysAgoInstant = today.minusDays(6).atStartOfDay(KST).plusHours(1).toInstant();
        Instant outsideWindowInstant = today.minusDays(8).atStartOfDay(KST).plusHours(1).toInstant();

        insertBlock("오늘 블록", "EXPANSION", todayInstant);
        insertBlock("6일 전 블록", "FUTURE", sixDaysAgoInstant);
        insertBlock("창 밖 블록(8일 전)", "STABLE", outsideWindowInstant);

        // RelationType.values() 순서: FUTURE(0), INNOVATION(1), STABLE(2), EXPANSION(3)
        mockMvc.perform(get("/api/dashboard/trends").param("period", "DAILY")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(7))
                .andExpect(jsonPath("$.data.items[0].period").value(dayLabel(today.minusDays(6))))
                .andExpect(jsonPath("$.data.items[6].period").value(dayLabel(today)))
                .andExpect(jsonPath("$.data.items[0].categories[0].relationType").value("FUTURE"))
                .andExpect(jsonPath("$.data.items[0].categories[0].count").value(1))
                .andExpect(jsonPath("$.data.items[6].categories[3].relationType").value("EXPANSION"))
                .andExpect(jsonPath("$.data.items[6].categories[3].count").value(1))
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
    @DisplayName("relationType이 없는 Block은 어느 카테고리에도 집계되지 않는다")
    void unclassifiedBlockIsNotCounted() throws Exception {
        insertBlock("미분류 블록", null, thisWeekMonday().atStartOfDay(KST).plusHours(1).toInstant());

        mockMvc.perform(get("/api/dashboard/trends").param("period", "WEEKLY")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[3].categories[0].count").value(0))
                .andExpect(jsonPath("$.data.items[3].categories[1].count").value(0))
                .andExpect(jsonPath("$.data.items[3].categories[2].count").value(0))
                .andExpect(jsonPath("$.data.items[3].categories[3].count").value(0));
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

    @TestConfiguration(proxyBeanMethods = false)
    static class JdbcTemplateConfiguration {

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }
    }
}
