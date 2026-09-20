package com.palgam.application.dashboard;

import com.palgam.api.dashboard.dto.DashboardSummaryResponse;
import com.palgam.api.dashboard.dto.ScoreDistributionItemResponse;
import com.palgam.api.dashboard.dto.SignalCountResponse;
import com.palgam.domain.collection.Block;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.trend.WeeklyInsight;
import com.palgam.domain.trend.WeeklyInsightRepository;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.ai.ClaudeHaikuClient;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 홈 대시보드 요약. {@code docs/specs/dashboard-summary.md} 참고.
 *
 * <p>{@code users.last_visited_at}를 이 서비스가 직접 갱신한다 — 요약 조회 자체가 "방문"이다.
 * 그래서 이 서비스는 읽기 전용 트랜잭션이 아니다.
 */
@Service
@Transactional
public class DashboardSummaryService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final int SUMMARY_INPUT_BLOCK_LIMIT = 5;
    private static final int[] SCORE_DISTRIBUTION_TIER_UPPER_BOUNDS = {0, 20, 34, 46};

    private final UserRepository userRepository;
    private final BlockRepository blockRepository;
    private final WeeklyInsightRepository weeklyInsightRepository;
    private final ClaudeHaikuClient claudeHaikuClient;
    private final BigDecimal highScoreThreshold;

    public DashboardSummaryService(UserRepository userRepository,
                                   BlockRepository blockRepository,
                                   WeeklyInsightRepository weeklyInsightRepository,
                                   ClaudeHaikuClient claudeHaikuClient,
                                   @Value("${dashboard.high-score-threshold}") BigDecimal highScoreThreshold) {
        this.userRepository = userRepository;
        this.blockRepository = blockRepository;
        this.weeklyInsightRepository = weeklyInsightRepository;
        this.claudeHaikuClient = claudeHaikuClient;
        this.highScoreThreshold = highScoreThreshold;
    }

    public DashboardSummaryResponse getSummary(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));

        Instant now = Instant.now();
        Instant lastVisitedAt = user.getLastVisitedAt();
        long newSeedCountSinceLastVisit = lastVisitedAt == null
                ? 0L
                : blockRepository.countByCreatedAtGreaterThanEqual(lastVisitedAt);
        user.updateLastVisitedAt(now);

        LocalDate thisWeekStart = mondayOf(now);
        LocalDate lastWeekStart = thisWeekStart.minusWeeks(1);
        LocalDate twoWeeksAgoStart = thisWeekStart.minusWeeks(2);
        Instant thisWeekStartInstant = thisWeekStart.atStartOfDay(KST).toInstant();
        Instant lastWeekStartInstant = lastWeekStart.atStartOfDay(KST).toInstant();
        Instant twoWeeksAgoStartInstant = twoWeeksAgoStart.atStartOfDay(KST).toInstant();

        SignalCountResponse newSignalCount = newSignalCount(thisWeekStartInstant, lastWeekStartInstant);
        SignalCountResponse risingSignalCount = risingSignalCount(
                now, thisWeekStartInstant, lastWeekStartInstant, twoWeeksAgoStartInstant);
        SignalCountResponse highScoreSignalCount = highScoreSignalCount(thisWeekStartInstant);
        String weeklyTrendSummary = getOrGenerateWeeklyTrendSummary(thisWeekStart);
        List<ScoreDistributionItemResponse> scoreDistribution = scoreDistribution();

        return new DashboardSummaryResponse(
                user.getName(),
                newSeedCountSinceLastVisit,
                newSignalCount,
                risingSignalCount,
                highScoreSignalCount,
                weeklyTrendSummary,
                scoreDistribution);
    }

    private SignalCountResponse newSignalCount(Instant thisWeekStart, Instant lastWeekStart) {
        long thisWeek = blockRepository.countByCreatedAtGreaterThanEqual(thisWeekStart);
        long lastWeek = blockRepository.countCreatedBetween(lastWeekStart, thisWeekStart);
        return new SignalCountResponse(thisWeek, thisWeek - lastWeek);
    }

    /**
     * "지금 vs 지난주 월요일" 비교(이슈 정의 그대로)를 표시값으로 쓰고, 전주 대비 증감은
     * 같은 비교를 한 주 앞으로 당겨서("이번 주 월요일 vs 2주 전 월요일") 다시 계산한 값과의 차이다.
     */
    private SignalCountResponse risingSignalCount(
            Instant now, Instant thisWeekStart, Instant lastWeekStart, Instant twoWeeksAgoStart) {
        long thisWeek = blockRepository.countRisingBetween(lastWeekStart, now);
        long lastWeek = blockRepository.countRisingBetween(twoWeeksAgoStart, thisWeekStart);
        return new SignalCountResponse(thisWeek, thisWeek - lastWeek);
    }

    /** 표시값은 지금 시점 스냅샷, 전주 대비 증감은 "이번 주 월요일 0시(=지난주 마지막 시점)" 스냅샷과의 차이다. */
    private SignalCountResponse highScoreSignalCount(Instant thisWeekStart) {
        long thisWeek = blockRepository.countByLatestOverallScoreGreaterThanEqual(highScoreThreshold);
        long lastWeek = blockRepository.countByScoreAsOfGreaterThanEqual(highScoreThreshold, thisWeekStart);
        return new SignalCountResponse(thisWeek, thisWeek - lastWeek);
    }

    private List<ScoreDistributionItemResponse> scoreDistribution() {
        long[] counts = new long[5];
        for (BigDecimal score : blockRepository.findAllLatestOverallScores()) {
            counts[tierOf(score) - 1]++;
        }
        return List.of(
                new ScoreDistributionItemResponse(1, counts[0]),
                new ScoreDistributionItemResponse(2, counts[1]),
                new ScoreDistributionItemResponse(3, counts[2]),
                new ScoreDistributionItemResponse(4, counts[3]),
                new ScoreDistributionItemResponse(5, counts[4]));
    }

    /** 1단계 {@code =0}, 2~4단계는 상한 미만, 5단계는 나머지 전부. */
    private int tierOf(BigDecimal score) {
        if (score.signum() == 0) {
            return 1;
        }
        for (int tier = 0; tier < SCORE_DISTRIBUTION_TIER_UPPER_BOUNDS.length; tier++) {
            if (score.compareTo(BigDecimal.valueOf(SCORE_DISTRIBUTION_TIER_UPPER_BOUNDS[tier])) < 0) {
                return tier + 1;
            }
        }
        return 5;
    }

    /** 이번 주 요약이 이미 있으면 그걸 쓰고, 없으면 고득점 Block으로 Claude Haiku를 호출해 새로 만든다. */
    private String getOrGenerateWeeklyTrendSummary(LocalDate weekStart) {
        return weeklyInsightRepository.findByBusinessDivisionIsNullAndWeekStart(weekStart)
                .map(WeeklyInsight::getContent)
                .orElseGet(() -> generateAndCacheWeeklyTrendSummary(weekStart));
    }

    private String generateAndCacheWeeklyTrendSummary(LocalDate weekStart) {
        List<Block> topBlocks = blockRepository.findTopByLatestOverallScoreGreaterThanEqual(
                highScoreThreshold, PageRequest.ofSize(SUMMARY_INPUT_BLOCK_LIMIT));
        if (topBlocks.isEmpty()) {
            return null;
        }

        String summary = claudeHaikuClient.generateText(buildPrompt(topBlocks));
        if (summary == null) {
            return null;
        }

        try {
            weeklyInsightRepository.save(new WeeklyInsight(null, weekStart, summary));
        } catch (DataIntegrityViolationException e) {
            // 동시 요청이 먼저 저장했다 — 이번 응답은 방금 생성한 요약을 그대로 쓰고, 캐시는 그쪽에 맡긴다.
        }
        return summary;
    }

    private String buildPrompt(List<Block> blocks) {
        String bullets = blocks.stream()
                .map(block -> "- " + block.getTitle() + ": " + emptyToDash(block.getSummary()))
                .collect(Collectors.joining("\n"));
        return "다음은 이번 주 고득점 트렌드 시드 목록이다. 전체 경향을 공백 포함 최대 150자 이내의 한국어로 요약하라. "
                + "번호나 불릿 없이 문장으로만 답하라.\n\n" + bullets;
    }

    private String emptyToDash(String summary) {
        return summary == null || summary.isBlank() ? "-" : summary;
    }

    /** 이번 주 월요일(KST). */
    private LocalDate mondayOf(Instant instant) {
        LocalDate date = instant.atZone(KST).toLocalDate();
        return date.minusDays(date.getDayOfWeek().getValue() - 1L);
    }
}
