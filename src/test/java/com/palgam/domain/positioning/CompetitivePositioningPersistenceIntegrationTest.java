package com.palgam.domain.positioning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.palgam.TestcontainersConfiguration;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 3C 경쟁 포지셔닝 저장 계약 테스트.
 *
 * <p>고정 fixture만 사용한다. Python 파이프라인·외부 API·유료 AI 호출 없이 통과한다.
 * 컨텍스트가 Flyway 후 {@code ddl-auto=validate}로 기동하므로 migration과 엔티티가
 * 어긋나면 테스트 본문 실행 전에 실패한다.</p>
 *
 * <p>테스트를 트랜잭션으로 감싸지 않는다. PostgreSQL은 제약 위반이 나면 그 트랜잭션
 * 전체를 중단시키므로, 거부되는지 확인한 뒤 같은 트랜잭션에서 계속 조회할 수 없다.
 * 대신 매 테스트 시작 시 3C 테이블을 비운다.</p>
 */
@SpringBootTest
@Import({
        TestcontainersConfiguration.class,
        CompetitivePositioningPersistenceIntegrationTest.JdbcTemplateConfiguration.class
})
class CompetitivePositioningPersistenceIntegrationTest {

    /**
     * 제품 관측 {@code 1}은 공식 제품 근거 없이 저장할 수 없다.
     *
     * <p>행 사이의 관계라 CHECK로 표현되지 않는다. 적재 트랜잭션은 COMMIT 직전에 이
     * 함수를 호출하고, 위반이 있으면 예외가 나서 트랜잭션이 중단된다.</p>
     */
    private static final String PRODUCT_EVIDENCE_CONTRACT = "select assert_competitive_product_evidence()";

    private static final Instant WINDOW_END = Instant.parse("2026-09-15T00:00:00Z");
    private static final Instant WINDOW_START = WINDOW_END.minus(365, ChronoUnit.DAYS);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CompetitivePositioningRunRepository runRepository;

    @Autowired
    private CompetitiveObservationRepository observationRepository;

    @Autowired
    private CompetitivePositioningCoordinateRepository coordinateRepository;

    @Autowired
    private CompetitiveCompanyRepository companyRepository;

    @BeforeEach
    void clearCompetitiveTables() {
        jdbcTemplate.execute("""
                truncate table
                    competitive_observation_evidence,
                    competitive_observation,
                    competitive_positioning_coordinate,
                    competitive_positioning_run,
                    competitive_company
                restart identity cascade
                """);
    }

    @Test
    @DisplayName("3C 테이블이 Flyway로 생성되고 어떤 테이블도 분석 점수를 참조하지 않는다")
    void schemaIsCreatedAndStaysSeparateFromBlockAnalysis() {
        List<String> tables = jdbcTemplate.queryForList(
                """
                select table_name from information_schema.tables
                where table_schema = 'public' and table_name like 'competitive%'
                order by table_name
                """,
                String.class
        );

        assertThat(tables).containsExactly(
                "competitive_company",
                "competitive_observation",
                "competitive_observation_evidence",
                "competitive_positioning_coordinate",
                "competitive_positioning_run"
        );

        // 좌표는 5축 점수나 overall_score에 합산되지 않는다. 계산 결과가 분석 테이블에
        // 매달려 있으면 합산하지 않겠다는 약속이 구조로 지켜지지 않는다.
        Integer referencesToAnalysis = jdbcTemplate.queryForObject(
                """
                select count(*)
                from information_schema.table_constraints tc
                join information_schema.constraint_column_usage ccu
                    on ccu.constraint_name = tc.constraint_name
                where tc.constraint_type = 'FOREIGN KEY'
                  and tc.table_name like 'competitive%'
                  and ccu.table_name in ('block_analysis', 'block_axis_assessment')
                """,
                Integer.class
        );
        assertThat(referencesToAnalysis).isZero();
    }

    @Test
    @DisplayName("실행 헤더가 산식 버전과 정규화 상한을 보존해 과거 좌표를 재현할 수 있다")
    void runPreservesReproductionInputs() {
        insertRun("positioning-news-attr-loose/20260915", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);

        CompetitivePositioningRun run = runRepository
                .findByRunKey("positioning-news-attr-loose/20260915")
                .orElseThrow();

        assertThat(run.getFormulaVersion()).isEqualTo("positioning-news-attr-loose");
        assertThat(run.getCompetitorSetVersion()).isEqualTo("competitive-sets-v2");
        assertThat(run.getQueryVersion()).isEqualTo("queries-v4");
        assertThat(run.getNewsAttribution()).isEqualTo(NewsAttribution.LOOSE);
        assertThat(run.getScaleNews()).isEqualByComparingTo("1710.7500");
        assertThat(run.getScalePatent()).isNull();
        assertThat(run.getMinimumMarketActivity()).isEqualByComparingTo("20.00");

        // basis와 제외된 가중치가 남아야 READY_PARTIAL_BASIS를 완결된 3C 좌표로
        // 오해하지 않는다.
        assertThat(run.getBasis().isArray()).isTrue();
        assertThat(run.getBasis().get(0).asText()).isEqualTo("NEWS");
        assertThat(run.getBasisWeight()).isEqualByComparingTo("0.35");
    }

    @Test
    @DisplayName("좌표 조회는 가장 최근 실행 한 건을 먼저 고른다")
    void latestRunIsSelectable() {
        insertRun("older-run", "[\"NEWS\"]", "0.35", "1000.0000", WINDOW_END.minus(2, ChronoUnit.DAYS));
        insertRun("newer-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);

        Optional<CompetitivePositioningRun> latest = runRepository.findFirstByOrderByGeneratedAtDescIdDesc();

        assertThat(latest).isPresent();
        assertThat(latest.get().getRunKey()).isEqualTo("newer-run");
    }

    @Test
    @DisplayName("basis는 지표 코드의 닫힌 목록이며 빈 배열을 허용하지 않는다")
    void runBasisIsAClosedMetricList() {
        insertRun("basis-two-metrics", "[\"NEWS\", \"PRODUCT\"]", "0.60", "1710.7500", WINDOW_END);

        // 목록 밖 코드가 들어오면 어떤 축을 뺐는지 알 수 없다.
        assertThatThrownBy(() -> insertRun("basis-unknown", "[\"TRAFFIC\"]", "0.35", "1710.7500", WINDOW_END))
                .isInstanceOf(DataIntegrityViolationException.class);

        // 아무것도 측정하지 않은 실행은 좌표가 성립하지 않는다.
        assertThatThrownBy(() -> insertRun("basis-empty", "[]", "0.35", "1710.7500", WINDOW_END))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("비수집 관측은 NULL로 보존되고 0으로 읽히지 않는다")
    void uncollectedObservationIsStoredAsUnknown() {
        long runId = insertRun("uncollected-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);
        long blockId = insertBlock("3C 특허 미구성 시드");
        long companyId = insertCompany("lg-electronics", true);

        insertObservation(runId, blockId, companyId, "PATENT", "CATEGORY", null, "NOT_CONFIGURED", null, null);

        List<CompetitiveObservation> observations = observationRepository.findByRunIdAndBlockIdAndMetric(
                runId, blockId, PositioningMetric.PATENT
        );

        assertThat(observations).hasSize(1);
        CompetitiveObservation observation = observations.get(0);
        assertThat(observation.getStatus()).isEqualTo(ActivityStatus.NOT_CONFIGURED);
        assertThat(observation.getValue()).isNull();
        assertThat(observation.getStatus().hasObservedValue()).isFalse();

        // 비수집 상태가 숫자를 들고 있으면 집계 분모에 0으로 섞인다.
        assertThatThrownBy(() -> insertObservation(
                runId, blockId, companyId, "PATENT", "FEATURE", 0, "NOT_CONFIGURED", "dedup", 0
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("측정된 0과 비수집 NULL이 구분되어 저장된다")
    void measuredZeroIsNotTheSameAsUnknown() {
        long runId = insertRun("empty-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);
        long blockId = insertBlock("3C 0건 시드");
        long lgId = insertCompany("lg-electronics", true);
        long rivalId = insertCompany("samsung-electronics", false);

        insertObservation(runId, blockId, lgId, "NEWS", "FEATURE", 0, "EMPTY", "canonical_url", 0);
        insertObservation(runId, blockId, rivalId, "PATENT", "CATEGORY", null, "ALIAS_UNVERIFIED", null, null);

        assertThat(observationRepository.findByRunIdAndBlockId(runId, blockId))
                .extracting(o -> o.getStatus().name() + "|" + o.getValue())
                .containsExactlyInAnyOrder("EMPTY|0", "ALIAS_UNVERIFIED|null");

        // EMPTY는 "정해진 질의·기간에서 0건"이므로 0이 아닌 값을 가질 수 없다.
        assertThatThrownBy(() -> insertObservation(
                runId, blockId, lgId, "NEWS", "CATEGORY", 7, "EMPTY", "canonical_url", 9
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("귀속 규칙으로 0건이 된 관측은 COLLECTED로 값 0을 보존한다")
    void collectedKeepsZeroFromAttribution() {
        long runId = insertRun("attribution-zero-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);
        long blockId = insertBlock("3C 귀속 0건 시드");
        long companyId = insertCompany("midea", false);

        // 원문은 3건 잡혔으나 이 회사로 귀속된 기사가 0건인 실측 형태다.
        // 수집은 성공했으므로 EMPTY가 아니라 COLLECTED이며, 값 0은 측정된 0이다.
        insertObservation(runId, blockId, companyId, "NEWS", "FEATURE", 0, "COLLECTED", "canonical_url", 3);

        CompetitiveObservation observation = observationRepository.findByRunIdAndBlockId(runId, blockId).get(0);

        assertThat(observation.getStatus()).isEqualTo(ActivityStatus.COLLECTED);
        assertThat(observation.getStatus().hasObservedValue()).isTrue();
        assertThat(observation.getValue()).isZero();
        assertThat(observation.getRowCountRaw()).isEqualTo(3);
    }

    @Test
    @DisplayName("뉴스 관측은 카테고리·기능 질의를 따로 보존하고 같은 계층은 중복 적재되지 않는다")
    void newsKeepsBothQueryTiers() {
        long runId = insertRun("tier-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);
        long blockId = insertBlock("3C 로봇청소기 시드");
        long companyId = insertCompany("lg-electronics", true);

        insertObservation(runId, blockId, companyId, "NEWS", "CATEGORY", 425, "COLLECTED", "canonical_url", 499);
        insertObservation(runId, blockId, companyId, "NEWS", "FEATURE", 33, "COLLECTED", "canonical_url", 52);

        assertThat(observationRepository.findByRunIdAndBlockIdAndMetric(runId, blockId, PositioningMetric.NEWS))
                .extracting(o -> o.getQueryTier() + "|" + o.getValue() + "|" + o.getRowCountRaw())
                .containsExactlyInAnyOrder("CATEGORY|425|499", "FEATURE|33|52");

        // 같은 실행을 다시 적재해도 행이 늘지 않는다.
        assertThatThrownBy(() -> insertObservation(
                runId, blockId, companyId, "NEWS", "CATEGORY", 425, "COLLECTED", "canonical_url", 499
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("수집에 성공한 관측은 질의 문자열과 기간, 중복 제거 기준을 보존한다")
    void collectedObservationKeepsReproductionFields() {
        long runId = insertRun("reproduction-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);
        long blockId = insertBlock("3C 재현 시드");
        long companyId = insertCompany("lg-electronics", true);

        insertObservation(runId, blockId, companyId, "NEWS", "CATEGORY", 12, "COLLECTED", "canonical_url", 20);

        CompetitiveObservation observation = observationRepository.findByRunIdAndBlockId(runId, blockId).get(0);

        assertThat(observation.getQueryString()).isEqualTo("LG전자 로봇청소기");
        assertThat(observation.getWindowStart()).isEqualTo(WINDOW_START);
        assertThat(observation.getWindowEnd()).isEqualTo(WINDOW_END);
        assertThat(observation.getDedupMethod()).isEqualTo("canonical_url");

        // 기간과 중복 제거 기준이 없으면 같은 숫자를 다시 만들어낼 수 없다.
        assertThatThrownBy(() -> insertObservation(
                runId, blockId, companyId, "NEWS", "FEATURE", 12, "COLLECTED", null, 20
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("제품 관측 1은 공식 제품 근거 없이 계약 검증을 통과하지 못한다")
    void productPresenceRequiresOfficialProductEvidence() {
        long runId = insertRun("product-run", "[\"PRODUCT\"]", "0.25", null, WINDOW_END);
        long blockId = insertBlock("3C 제품 보유 시드");
        long companyId = insertCompany("samsung-electronics", false);
        long observationId = insertObservation(
                runId, blockId, companyId, "PRODUCT", "CATEGORY", 1, "COLLECTED", "official_catalog", 1
        );

        // 근거가 없으면 커밋 전 검증이 예외로 막는다.
        assertThatThrownBy(() -> jdbcTemplate.execute(PRODUCT_EVIDENCE_CONTRACT))
                .isInstanceOf(DataAccessException.class)
                .hasMessageContaining("공식 제품 근거가 없는 제품 관측");

        insertEvidence(observationId, "OFFICIAL_PRODUCT", "https://example.com/official/product");

        assertThatCode(() -> jdbcTemplate.execute(PRODUCT_EVIDENCE_CONTRACT)).doesNotThrowAnyException();

        // 같은 근거를 다시 적재해도 행이 늘지 않는다.
        assertThatThrownBy(() -> insertEvidence(
                observationId, "OFFICIAL_PRODUCT", "https://example.com/official/product"
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("좌표를 만들 수 없다고 판정한 행은 숫자를 갖지 않고 LOW_ACTIVITY는 Y를 갖지 않는다")
    void coordinateStatusMatchesAxisPresence() {
        long runId = insertRun("axis-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);
        long comparableId = insertBlock("3C 비교 가능 시드");
        long lowActivityId = insertBlock("3C 시장 미형성 시드");
        long notComparableId = insertBlock("3C 비교 불가 시드");

        insertCoordinate(runId, comparableId, "READY_PARTIAL_BASIS", "100.00", "39.45");
        insertCoordinate(runId, lowActivityId, "LOW_ACTIVITY", "12.30", null);
        insertCoordinate(runId, notComparableId, "NOT_COMPARABLE", null, null);

        assertThat(coordinateRepository.findByRunIdAndBlockIdIn(
                runId, List.of(comparableId, lowActivityId, notComparableId)
        ))
                .extracting(c -> c.getStatus() + "|" + c.getMarketActivityX() + "|" + c.getLgDeficitY())
                .containsExactlyInAnyOrder(
                        "READY_PARTIAL_BASIS|100.00|39.45",
                        "LOW_ACTIVITY|12.30|null",
                        "NOT_COMPARABLE|null|null"
                );

        assertThat(coordinateRepository.findByRunIdAndStatusIn(
                runId, List.of(CoordinateStatus.READY, CoordinateStatus.READY_PARTIAL_BASIS)
        )).hasSize(1);

        // 시장 미형성은 LG 결핍이 아니다.
        assertThatThrownBy(() -> insertCoordinate(runId, insertBlock("3C 잘못된 LOW_ACTIVITY"), "LOW_ACTIVITY", "12.30", "80.00"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("비교 불가 판정은 좌표 숫자를 가질 수 없다")
    void notComparableCannotCarryCoordinates() {
        long runId = insertRun("scope-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);
        long blockId = insertBlock("3C 사업영역 밖 시드");

        assertThatThrownBy(() -> insertCoordinate(runId, blockId, "NOT_COMPARABLE", "30.93", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("같은 실행의 같은 Block 좌표는 한 행이다")
    void coordinateIsUniquePerRunAndBlock() {
        long runId = insertRun("idempotent-run", "[\"NEWS\"]", "0.35", "1710.7500", WINDOW_END);
        long blockId = insertBlock("3C 멱등 시드");

        insertCoordinate(runId, blockId, "READY_PARTIAL_BASIS", "84.68", "0.00");

        assertThatThrownBy(() -> insertCoordinate(runId, blockId, "READY_PARTIAL_BASIS", "84.68", "0.00"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("회사는 company_key로 식별하고 뉴스·특허 별칭을 분리해 보존한다")
    void companyKeepsSeparateAliasLists() {
        insertCompany("lg-electronics", true);

        CompetitiveCompany company = companyRepository.findByCompanyKey("lg-electronics").orElseThrow();

        assertThat(company.isLg()).isTrue();
        assertThat(company.getNewsAliases().get(0).asText()).isEqualTo("LG전자");
        assertThat(company.getPatentAliases().get(0).asText()).isEqualTo("엘지전자");

        assertThatCode(() -> insertCompany("dreame", false)).doesNotThrowAnyException();
        assertThatThrownBy(() -> insertCompany("lg-electronics", true))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private long insertRun(String runKey, String basis, String basisWeight, String scaleNews, Instant generatedAt) {
        jdbcTemplate.update(
                """
                insert into competitive_positioning_run
                    (run_key, formula_version, competitor_set_version, query_version, news_attribution,
                     basis, basis_weight, scale_patent, scale_news, minimum_market_activity,
                     generated_at, created_at)
                values (?, ?, ?, ?, ?, cast(? as jsonb), ?, ?, ?, ?, ?, ?)
                """,
                runKey,
                "positioning-news-attr-loose",
                "competitive-sets-v2",
                "queries-v4",
                "LOOSE",
                basis,
                new BigDecimal(basisWeight),
                null,
                scaleNews == null ? null : new BigDecimal(scaleNews),
                new BigDecimal("20.00"),
                Timestamp.from(generatedAt),
                Timestamp.from(Instant.now())
        );
        return jdbcTemplate.queryForObject(
                "select id from competitive_positioning_run where run_key = ?",
                Long.class,
                runKey
        );
    }

    private long insertCompany(String companyKey, boolean lg) {
        jdbcTemplate.update(
                """
                insert into competitive_company
                    (company_key, display_name, is_lg, news_aliases, patent_aliases, created_at, updated_at)
                values (?, ?, ?, cast(? as jsonb), cast(? as jsonb), ?, ?)
                """,
                companyKey,
                lg ? "LG전자" : companyKey,
                lg,
                lg ? "[\"LG전자\", \"LG Electronics\"]" : "[]",
                lg ? "[\"엘지전자\"]" : "[]",
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now())
        );
        return jdbcTemplate.queryForObject(
                "select id from competitive_company where company_key = ?",
                Long.class,
                companyKey
        );
    }

    private long insertBlock(String title) {
        jdbcTemplate.update(
                """
                insert into block
                    (title, summary, business_division, keywords, created_at, updated_at)
                values (?, ?, ?, cast(? as jsonb), ?, ?)
                """,
                title,
                "3C fixture",
                "LIVING_SOLUTION",
                "[]",
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now())
        );
        return jdbcTemplate.queryForObject(
                "select id from block where title = ? order by id desc limit 1",
                Long.class,
                title
        );
    }

    private long insertObservation(
            long runId,
            long blockId,
            long companyId,
            String metric,
            String queryTier,
            Integer value,
            String status,
            String dedupMethod,
            Integer rowCountRaw
    ) {
        boolean collected = "COLLECTED".equals(status) || "EMPTY".equals(status);
        jdbcTemplate.update(
                """
                insert into competitive_observation
                    (run_id, block_id, company_id, metric, query_tier, value, status,
                     window_start, window_end, query_string, collected_at, dedup_method, row_count_raw)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                runId,
                blockId,
                companyId,
                metric,
                queryTier,
                value,
                status,
                collected ? Timestamp.from(WINDOW_START) : null,
                collected ? Timestamp.from(WINDOW_END) : null,
                "LG전자 로봇청소기",
                Timestamp.from(WINDOW_END),
                dedupMethod,
                rowCountRaw
        );
        return jdbcTemplate.queryForObject(
                """
                select id from competitive_observation
                where run_id = ? and block_id = ? and company_id = ? and metric = ? and query_tier = ?
                """,
                Long.class,
                runId,
                blockId,
                companyId,
                metric,
                queryTier
        );
    }

    private void insertEvidence(long observationId, String evidenceType, String url) {
        jdbcTemplate.update(
                """
                insert into competitive_observation_evidence
                    (observation_id, evidence_type, url, captured_at, note)
                values (?, ?, ?, ?, ?)
                """,
                observationId,
                evidenceType,
                url,
                Timestamp.from(WINDOW_END),
                "공식 카탈로그 확인"
        );
    }

    private void insertCoordinate(long runId, long blockId, String status, String x, String y) {
        jdbcTemplate.update(
                """
                insert into competitive_positioning_coordinate
                    (run_id, block_id, news_activity, news_gap, market_activity_x, lg_deficit_y,
                     status, reason, scope_rationale)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                runId,
                blockId,
                x == null ? null : new BigDecimal(x),
                y == null ? null : new BigDecimal(y).movePointLeft(2),
                x == null ? null : new BigDecimal(x),
                y == null ? null : new BigDecimal(y),
                status,
                null,
                null
        );
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class JdbcTemplateConfiguration {

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }
    }
}
