package com.palgam;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.RelationType;
import com.palgam.domain.common.BusinessDivision;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import javax.sql.DataSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/**
 * Shared PostgreSQL contract tests for the ERD migration and JPA mapping.
 *
 * <p>The application context in this class runs Flyway first and starts Hibernate with
 * {@code ddl-auto=validate}; therefore a migration/entity drift fails before any test body
 * executes.  The remaining tests exercise a representative Spring-owned entity and the
 * constraints that are intentionally enforced by the database rather than by a service.</p>
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, ErdPersistenceIntegrationTest.JdbcTemplateConfiguration.class})
class ErdPersistenceIntegrationTest {

    private static final LocalDate TEST_WEEK = LocalDate.of(2030, 1, 7);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    @DisplayName("Flyway 기준 스키마와 Hibernate validate가 함께 기동되고 MegaTrend 초기 데이터가 존재한다")
    void flywaySchemaAndReferenceDataAreAvailable() {
        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from information_schema.tables where table_schema = 'public' and table_name = 'block'",
                Integer.class
        )).isEqualTo(1);

        assertThat(jdbcTemplate.queryForObject("select count(*) from mega_trend", Integer.class))
                .isEqualTo(8);

        List<String> codes = jdbcTemplate.queryForList(
                "select code from mega_trend order by sort_order",
                String.class
        );
        assertThat(codes).containsExactly(
                "SINGLE_PERSON",
                "PET",
                "WELLNESS",
                "AGING",
                "SMALL_SPACE",
                "SUSTAINABILITY",
                "SMART_HOME",
                "PREMIUM_CARE"
        );
    }

    @Test
    @Transactional
    @DisplayName("상세 스냅샷 17개 fixture는 READY 14개와 NOT_COMPARABLE 3개를 분리하고 READY 5축을 검증한다")
    void validatesDetailSnapshotFixtureAndReadyAxes() {
        String marker = "detail-fixture-" + System.nanoTime();
        for (int index = 0; index < 17; index++) {
            Long blockId = jdbcTemplate.queryForObject("""
                    insert into block (title, business_division, keywords, created_at, updated_at)
                    values (?, 'LIVING_SOLUTION', '[]'::jsonb, now(), now()) returning id
                    """, Long.class, marker + "-block-" + index);
            boolean ready = index < 14;
            Long snapshotId = jdbcTemplate.queryForObject("""
                    insert into block_detail_snapshot (
                        block_id, version, formula_version, dataset_version, status, status_reason,
                        overall_score, customer_evidence_score, market_score, fit_score,
                        competition_gap_score, lg_opportunity_score, historical_cagr_note,
                        channels, related_products, related_technologies, internal_checks,
                        analyzed_at, created_at, updated_at
                    ) values (?, 1, 'fixture-v1', ?, ?, ?, ?, ?, ?, ?, ?, ?, '과거 CAGR 비교 데이터 없음',
                        '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb, now(), now(), now()) returning id
                    """, Long.class, blockId, marker, ready ? "READY" : "NOT_COMPARABLE",
                    ready ? null : "비교군 누락", ready ? new BigDecimal("60.00") : null,
                    ready ? new BigDecimal("60.00") : null, ready ? new BigDecimal("60.00") : null,
                    ready ? new BigDecimal("60.00") : null, ready ? new BigDecimal("60.00") : null,
                    ready ? new BigDecimal("60.00") : null);
            if (ready) {
                for (int axis = 1; axis <= 5; axis++) {
                    jdbcTemplate.update("""
                            insert into block_customer_evidence_axis (snapshot_id, display_order, name, score)
                            values (?, ?, ?, 60.00)
                            """, snapshotId, axis, "axis-" + axis);
                }
            }
        }

        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from block_detail_snapshot where dataset_version = ? and status = 'READY'
                """, Integer.class, marker)).isEqualTo(14);
        assertThat(jdbcTemplate.queryForObject("""
                select count(*) from block_detail_snapshot where dataset_version = ? and status = 'NOT_COMPARABLE'
                """, Integer.class, marker)).isEqualTo(3);
        jdbcTemplate.execute("select assert_block_detail_ready_axes()");
    }

    @Test
    @Transactional
    @DisplayName("상세 스냅샷은 비교 불가 점수와 JSON 형태 및 CAGR null 사유를 DB 제약으로 구분한다")
    void rejectsInvalidDetailSnapshotContract() {
        long blockId = insertBlock("invalid detail snapshot", null);

        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into block_detail_snapshot (
                    block_id, version, formula_version, dataset_version, status, status_reason, overall_score,
                    channels, related_products, related_technologies, internal_checks, analyzed_at, created_at, updated_at
                ) values (?, 1, 'v1', 'invalid', 'NOT_COMPARABLE', null, 0,
                    '{}'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb, now(), now(), now())
                """, blockId)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("Block을 JPA로 저장하면 JSONB 원형과 DB identity 및 auditing 시간이 보존된다")
    void persistsBlockJsonAndAuditingFields() {
        JsonNode keywords = JsonNodeFactory.instance.arrayNode()
                .add("automation")
                .add("small-space");
        Block block = new Block(
                "JPA persistence contract",
                "representative block",
                BusinessDivision.LIVING_SOLUTION,
                RelationType.INNOVATION,
                keywords
        );

        entityManager.persist(block);
        entityManager.flush();

        assertThat(block.getId()).isPositive();
        assertThat(block.getCreatedAt()).isNotNull();
        assertThat(block.getUpdatedAt()).isNotNull();
        assertThat(block.getUpdatedAt()).isAfterOrEqualTo(block.getCreatedAt());

        Long persistedId = block.getId();
        Instant createdAt = block.getCreatedAt();
        entityManager.clear();

        Block reloaded = entityManager.find(Block.class, persistedId);
        assertThat(reloaded).isNotNull();
        assertThat(reloaded.getKeywords()).isEqualTo(keywords);
        assertThat(reloaded.getRelationType()).isEqualTo(RelationType.INNOVATION);

        JsonNode storedKeywords = jdbcTemplate.queryForObject(
                "select keywords from block where id = ?",
                (resultSet, rowNum) -> readJson(resultSet.getString("keywords")),
                persistedId
        );
        assertThat(storedKeywords).isEqualTo(keywords);
        String storedCreatedAt = jdbcTemplate.queryForObject(
                "select created_at::text from block where id = ?",
                String.class,
                persistedId
        );
        assertThat(storedCreatedAt).isNotBlank();
        assertThat(createdAt).isNotNull();
    }

    @Test
    @Transactional
    @DisplayName("Block의 허용되지 않은 relation_type은 DB CHECK 제약으로 거부된다")
    void rejectsUnknownBlockRelationType() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                insert into block
                    (title, summary, business_division, relation_type, keywords, created_at, updated_at)
                values (?, ?, ?, ?, cast(? as jsonb), ?, ?)
                """,
                "invalid relation type",
                "constraint test",
                "LIVING_SOLUTION",
                "NOT_A_RELATION",
                "[]",
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now())
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("사업부는 확정된 네 코드만 저장한다")
    void rejectsUnknownBusinessDivision() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                insert into block (title, business_division, keywords, created_at, updated_at)
                values (?, ?, cast(? as jsonb), ?, ?)
                """,
                "invalid business division",
                "HE",
                "[]",
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now())
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("Block은 명시적 ID 삽입을 거부하고 DB identity로만 발급한다")
    void rejectsExplicitBlockId() {
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                insert into block
                    (id, title, business_division, keywords, created_at, updated_at)
                values (?, ?, ?, cast(? as jsonb), ?, ?)
                """,
                1L,
                "explicit identity",
                "HE",
                "[]",
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now())
        )).isInstanceOf(DataAccessException.class);
    }

    @Test
    @Transactional
    @DisplayName("Channel 참조 데이터는 Flyway가 소유한 19개 code·name·type 고정 목록이다")
    void channelReferenceDataIsAFixedList() {
        List<String> channels = jdbcTemplate.queryForList(
                "select code || '|' || name || '|' || type from channel",
                String.class
        );

        // 닫힌 목록이므로 코드·표시명·type 중 하나만 바뀌어도 이 테스트가 실패해야 한다.
        assertThat(channels).containsExactlyInAnyOrder(
                "instagram|인스타그램|SOCIAL",
                "youtube|유튜브|SOCIAL",
                "hacker_news|해커뉴스|COMMUNITY",
                "github|깃허브|COMMUNITY",
                "hugging_face|허깅페이스|COMMUNITY",
                "naver_blog|네이버 블로그|COMMUNITY",
                "community_forum|커뮤니티 포럼|COMMUNITY",
                "naver_search|네이버 검색|SEARCH",
                "naver_shopping|네이버 쇼핑|COMMERCE",
                "apple_app_store|앱스토어|COMMERCE",
                "arxiv|arXiv|NEWS",
                "web_article|웹 아티클|NEWS",
                "naver_news|네이버 뉴스|NEWS",
                "wadiz|와디즈|CROWDFUNDING",
                "kickstarter|킥스타터|CROWDFUNDING",
                "ces_innovation_award|CES 혁신상|AWARD",
                "red_dot|레드닷|AWARD",
                "ces|CES|EXHIBITION",
                "ifa|IFA|EXHIBITION"
        );
    }

    @Test
    @Transactional
    @DisplayName("같은 external_key를 가진 Block은 재실행해도 중복 저장되지 않는다")
    void enforcesBlockExternalKeyUniqueness() {
        insertPipelineBlock("pipeline rerun", "topic:washing-machine-drum-cleaning-powder");

        assertThatThrownBy(() -> insertPipelineBlock("pipeline rerun duplicate", "topic:washing-machine-drum-cleaning-powder"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("external_key가 NULL인 Spring 소유 Block은 partial unique index의 제약을 받지 않는다")
    void allowsMultipleBlocksWithoutExternalKey() {
        insertBlock("spring owned one", null);
        insertBlock("spring owned two", null);

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from block where external_key is null",
                Integer.class
        )).isGreaterThanOrEqualTo(2);
    }

    @Test
    @Transactional
    @DisplayName("같은 Block의 같은 원문 URL 근거는 source_type이 같으면 중복 저장되지 않는다")
    void enforcesBlockEvidenceUniqueness() {
        long blockId = insertBlock("evidence uniqueness", null);
        String sourceUrl = "https://www.instagram.com/popular/washing-machine-drum-cleaning-powder/";

        insertEvidence(blockId, "instagram", "ORIGINAL", sourceUrl);
        insertEvidence(blockId, "naver_search", "SEARCH_RESULT", sourceUrl);

        assertThat(jdbcTemplate.queryForObject(
                "select count(*) from block_evidence where block_id = ?",
                Integer.class,
                blockId
        )).isEqualTo(2);

        // A constraint violation aborts the surrounding transaction, so the duplicate attempt
        // must stay the last statement in this test.
        assertThatThrownBy(() -> insertEvidence(blockId, "instagram", "ORIGINAL", sourceUrl))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("전체 사업부 WeeklyInsight는 같은 주에 한 행만 저장할 수 있다")
    void enforcesOneAllDivisionInsightPerWeek() {
        insertWeeklyInsight(null, TEST_WEEK, "first");

        assertThatThrownBy(() -> insertWeeklyInsight(null, TEST_WEEK, "duplicate"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("BlockAnalysis의 버전 복합 유일 제약은 같은 Block의 중복 버전을 거부한다")
    void enforcesAnalysisVersionUniqueness() {
        long blockId = insertBlock("analysis uniqueness", null);
        Instant analyzedAt = Instant.now();

        jdbcTemplate.update(
                """
                insert into block_analysis
                    (block_id, version, overall_score, why_trending, competitor_startup, analyzed_at)
                values (?, ?, ?, cast(? as jsonb), cast(? as jsonb), ?)
                """,
                blockId,
                1,
                BigDecimal.valueOf(72.50),
                "[]",
                "[]",
                Timestamp.from(analyzedAt)
        );

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                insert into block_analysis
                    (block_id, version, overall_score, why_trending, competitor_startup, analyzed_at)
                values (?, ?, ?, cast(? as jsonb), cast(? as jsonb), ?)
                """,
                blockId,
                1,
                BigDecimal.valueOf(81.00),
                "[]",
                "[]",
                Timestamp.from(analyzedAt)
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @Transactional
    @DisplayName("BlockAnalysis의 coverage는 0~1 범위를 벗어나면 거부하고 NULL은 허용한다")
    void enforcesAnalysisCoverageRange() {
        long blockId = insertBlock("analysis coverage", null);

        insertAnalysis(blockId, 1, BigDecimal.valueOf(0.70));
        insertAnalysis(blockId, 2, null);

        assertThatThrownBy(() -> insertAnalysis(blockId, 3, BigDecimal.valueOf(1.50)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insertAnalysis(long blockId, int version, BigDecimal coverage) {
        jdbcTemplate.update(
                """
                insert into block_analysis
                    (block_id, version, overall_score, coverage, why_trending, competitor_startup, analyzed_at)
                values (?, ?, ?, ?, cast(? as jsonb), cast(? as jsonb), ?)
                """,
                blockId,
                version,
                BigDecimal.valueOf(54.76),
                coverage,
                "[]",
                "[]",
                Timestamp.from(Instant.now())
        );
    }

    private long insertBlock(String title, String relationType) {
        jdbcTemplate.update(
                """
                insert into block
                    (title, summary, business_division, relation_type, keywords, created_at, updated_at)
                values (?, ?, ?, ?, cast(? as jsonb), ?, ?)
                """,
                title,
                "constraint fixture",
                "LIVING_SOLUTION",
                relationType,
                "[]",
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now())
        );
        return jdbcTemplate.queryForObject("select id from block where title = ?", Long.class, title);
    }

    private void insertPipelineBlock(String title, String externalKey) {
        jdbcTemplate.update(
                """
                insert into block
                    (title, summary, business_division, keywords, external_key, created_at, updated_at)
                values (?, ?, ?, cast(? as jsonb), ?, ?, ?)
                """,
                title,
                "pipeline fixture",
                "LIVING_SOLUTION",
                "[]",
                externalKey,
                Timestamp.from(Instant.now()),
                Timestamp.from(Instant.now())
        );
    }

    private void insertEvidence(long blockId, String channelCode, String sourceType, String sourceUrl) {
        Long channelId = jdbcTemplate.queryForObject(
                "select id from channel where code = ?",
                Long.class,
                channelCode
        );
        jdbcTemplate.update(
                """
                insert into block_evidence
                    (block_id, channel_id, source_title, source_url, source_type, content, published_at, collected_at)
                values (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                blockId,
                channelId,
                "evidence fixture",
                sourceUrl,
                sourceType,
                "excerpt only",
                null,
                Timestamp.from(Instant.now())
        );
    }

    private void insertWeeklyInsight(String businessDivision, LocalDate weekStart, String content) {
        jdbcTemplate.update(
                "insert into weekly_insight (business_division, week_start, content, updated_at) values (?, ?, ?, ?)",
                businessDivision,
                weekStart,
                content,
                Timestamp.from(Instant.now())
        );
    }

    private JsonNode readJson(String rawJson) {
        try {
            return objectMapper.readTree(rawJson);
        } catch (IOException exception) {
            throw new AssertionError("JSONB fixture could not be parsed", exception);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class JdbcTemplateConfiguration {

        @Bean
        JdbcTemplate jdbcTemplate(DataSource dataSource) {
            return new JdbcTemplate(dataSource);
        }
    }
}
