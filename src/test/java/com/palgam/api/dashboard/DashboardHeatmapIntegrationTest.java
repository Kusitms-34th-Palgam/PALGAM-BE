package com.palgam.api.dashboard;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.palgam.TestcontainersConfiguration;
import com.palgam.api.dashboard.dto.DashboardHeatmapResponse;
import com.palgam.api.dashboard.dto.HeatmapCellResponse;
import com.palgam.api.dashboard.dto.HeatmapRowResponse;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockEvidence;
import com.palgam.domain.collection.BlockEvidenceRepository;
import com.palgam.domain.collection.BlockMegaTrend;
import com.palgam.domain.collection.BlockMegaTrendRepository;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.collection.Channel;
import com.palgam.domain.collection.ChannelRepository;
import com.palgam.domain.collection.SourceType;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.trend.MegaTrend;
import com.palgam.domain.trend.MegaTrendRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.common.ApiResponse;
import com.palgam.global.security.JwtProvider;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DashboardHeatmapIntegrationTest {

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
    private BlockMegaTrendRepository blockMegaTrendRepository;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Autowired
    private MegaTrendRepository megaTrendRepository;

    @Autowired
    private ChannelRepository channelRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final java.util.Map<Long, Long> snapshotIdByBlockId = new java.util.HashMap<>();
    private final java.util.Map<Long, Integer> evidenceOrderBySnapshotId = new java.util.HashMap<>();

    private String accessToken;
    private MegaTrend singlePerson;
    private MegaTrend pet;
    private MegaTrend wellness;
    private Channel instagram;
    private Channel youtube;
    private Channel naverBlog;

    @BeforeEach
    void seedData() {
        long unique = System.nanoTime();
        User user = userRepository.save(new User(
                "heatmap-test-" + unique, "테스트 사용자", "heatmap-test-" + unique + "@example.com",
                BusinessDivision.LIVING_SOLUTION, passwordEncoder.encode("password")));
        accessToken = jwtProvider.createAccessToken(user.getId());

        singlePerson = megaTrendByCode("SINGLE_PERSON");
        pet = megaTrendByCode("PET");
        wellness = megaTrendByCode("WELLNESS");
        instagram = channelByCode("instagram");
        youtube = channelByCode("youtube");
        naverBlog = channelByCode("naver_blog");
    }

    private MegaTrend megaTrendByCode(String code) {
        return megaTrendRepository.findAll().stream()
                .filter(mt -> mt.getCode().equals(code))
                .findFirst().orElseThrow();
    }

    private Channel channelByCode(String code) {
        return channelRepository.findAll().stream()
                .filter(c -> c.getCode().equals(code))
                .findFirst().orElseThrow();
    }

    private Block createBlockWithMegaTrend(String title, MegaTrend megaTrend) {
        Block block = blockRepository.save(new Block(
                title, null, BusinessDivision.LIVING_SOLUTION, JsonNodeFactory.instance.arrayNode()));
        blockMegaTrendRepository.save(new BlockMegaTrend(block, megaTrend, (short) 1));
        return block;
    }

    private long ensureSnapshot(Block block) {
        return snapshotIdByBlockId.computeIfAbsent(block.getId(), blockId -> {
            Instant now = Instant.now();
            return jdbcTemplate.queryForObject(
                    """
                    insert into block_detail_snapshot (
                        block_id, version, formula_version, dataset_version, status,
                        historical_cagr_note, channels, related_products, related_technologies, internal_checks,
                        analyzed_at, created_at, updated_at
                    ) values (
                        ?, 1, 'heatmap-test-v1', 'heatmap-dataset-v1', 'PARTIAL',
                        '비교 가능한 과거 데이터 없음', '[]'::jsonb, '[]'::jsonb, '[]'::jsonb, '{}'::jsonb,
                        ?, ?, ?
                    ) returning id
                    """,
                    Long.class,
                    blockId, java.sql.Timestamp.from(now), java.sql.Timestamp.from(now), java.sql.Timestamp.from(now));
        });
    }

    private void addEvidence(Block block, Channel channel, SourceType sourceType, String sourceUrl) {
        long snapshotId = ensureSnapshot(block);
        int order = evidenceOrderBySnapshotId.merge(snapshotId, 1, Integer::sum);
        jdbcTemplate.update(
                """
                insert into block_customer_evidence (
                    snapshot_id, display_order, title, evidence_date, summary, url,
                    source_type, source_role, channel, canonical_key
                ) values (
                    ?, ?, '근거 제목', DATE '2026-09-01', '근거 요약', ?,
                    'BLOG_POST', 'THIRD_PARTY', ?, ?
                )
                """,
                snapshotId, order, sourceUrl, channel.getCode(), "canonical-" + snapshotId + "-" + order);
    }

    @Test
    @Transactional
    @DisplayName("행/열 총계, 셀 값, 행 내 중복 집계를 정확히 계산한다")
    void computesHeatmapCorrectly() throws Exception {
        // SINGLE_PERSON 블록1: instagram + youtube 둘 다 근거 있음 -> 행 안에서 두 셀에 중복 집계
        Block block1 = createBlockWithMegaTrend("블록1", singlePerson);
        addEvidence(block1, instagram, SourceType.ORIGINAL, "https://example.com/1-insta");
        addEvidence(block1, youtube, SourceType.ORIGINAL, "https://example.com/1-youtube");

        // SINGLE_PERSON 블록2: instagram만
        Block block2 = createBlockWithMegaTrend("블록2", singlePerson);
        addEvidence(block2, instagram, SourceType.ORIGINAL, "https://example.com/2-insta");

        // PET 블록3: instagram에 근거 2개(서로 다른 URL) -> 같은 채널이니 distinct로 1만 세야 함
        Block block3 = createBlockWithMegaTrend("블록3", pet);
        addEvidence(block3, instagram, SourceType.ORIGINAL, "https://example.com/3-insta-a");
        addEvidence(block3, instagram, SourceType.SEARCH_RESULT, "https://example.com/3-insta-b");

        // WELLNESS 블록4: naver_blog만
        Block block4 = createBlockWithMegaTrend("블록4", wellness);
        addEvidence(block4, naverBlog, SourceType.ORIGINAL, "https://example.com/4-blog");

        // SINGLE_PERSON 블록5: 근거 없음 -> 어느 셀에도 안 잡혀서 rowTotal(셀 합)에 영향 없음
        createBlockWithMegaTrend("블록5", singlePerson);

        String body = mockMvc.perform(get("/api/dashboard/channel-category-heatmap")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        DashboardHeatmapResponse response = objectMapper.readValue(
                        body, new TypeReference<ApiResponse<DashboardHeatmapResponse>>() {
                        })
                .data();

        // 행 3개(연결된 블록 있는 메가트렌드만), rowTotal 내림차순 -> SINGLE_PERSON이 1위 고정.
        // instagram 2 + youtube 1 + naver_blog 0 = 3 (셀 값들의 합)
        assertThat(response.rows()).hasSize(3);
        assertThat(response.rows().get(0).megaTrend()).isEqualTo(singlePerson.getName());
        assertThat(response.rows().get(0).rowTotal()).isEqualTo(3);

        // 열 3개, columnTotal 내림차순 -> instagram(3)이 1위 고정
        assertThat(response.columnTotals()).hasSize(3);
        assertThat(response.columnTotals().get(0).channel()).isEqualTo(instagram.getName());
        assertThat(response.columnTotals().get(0).total()).isEqualTo(3);

        HeatmapRowResponse singlePersonRow = response.rows().stream()
                .filter(row -> row.megaTrend().equals(singlePerson.getName())).findFirst().orElseThrow();
        long instagramCell = cellCount(singlePersonRow.cells(), instagram.getName());
        long youtubeCell = cellCount(singlePersonRow.cells(), youtube.getName());
        long naverBlogCell = cellCount(singlePersonRow.cells(), naverBlog.getName());
        assertThat(instagramCell).isEqualTo(2);
        assertThat(youtubeCell).isEqualTo(1);
        // rowTotal은 그 행 셀 값들의 합 그 자체
        assertThat(instagramCell + youtubeCell + naverBlogCell).isEqualTo(singlePersonRow.rowTotal());

        HeatmapRowResponse petRow = response.rows().stream()
                .filter(row -> row.megaTrend().equals(pet.getName())).findFirst().orElseThrow();
        // 같은 채널에 근거 2개라도 distinct라서 1
        assertThat(cellCount(petRow.cells(), instagram.getName())).isEqualTo(1);
        assertThat(petRow.rowTotal()).isEqualTo(1);
    }

    private long cellCount(List<HeatmapCellResponse> cells, String channel) {
        return cells.stream().filter(cell -> cell.channel().equals(channel))
                .findFirst().orElseThrow().count();
    }

    @Test
    @DisplayName("토큰 없이 요청하면 401을 반환한다")
    void rejectsRequestWithoutToken() throws Exception {
        mockMvc.perform(get("/api/dashboard/channel-category-heatmap"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("AUTH_002"));
    }
}
