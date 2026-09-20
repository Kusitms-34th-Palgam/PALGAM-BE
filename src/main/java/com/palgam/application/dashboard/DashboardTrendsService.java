package com.palgam.application.dashboard;

import com.palgam.api.dashboard.dto.CategoryCountResponse;
import com.palgam.api.dashboard.dto.DashboardTrendsResponse;
import com.palgam.api.dashboard.dto.TrendBucketResponse;
import com.palgam.api.dashboard.dto.TrendPeriod;
import com.palgam.domain.collection.BlockBusinessDivisionCreatedAt;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.common.BusinessDivision;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 카테고리(BusinessDivision)별 신규 급상승 시드(Block) 개수의 기간별 누적 추이.
 * {@code docs/specs/dashboard-trends.md} 참고.
 *
 * <p>기간 경계는 KST(Asia/Seoul) 기준이다 — 대시보드 라벨("8월 1일", "8월 1째주")이
 * 한국 사용자 기준 날짜와 어긋나면 안 된다. 주는 월요일 시작(ISO)이다.
 */
@Service
@Transactional(readOnly = true)
public class DashboardTrendsService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final int WEEKLY_BUCKET_COUNT = 4;
    private static final int DAILY_BUCKET_COUNT = 7;

    private final BlockRepository blockRepository;

    public DashboardTrendsService(BlockRepository blockRepository) {
        this.blockRepository = blockRepository;
    }

    public DashboardTrendsResponse getTrends(TrendPeriod period) {
        List<Bucket> buckets = period == TrendPeriod.DAILY ? dailyBuckets() : weeklyBuckets();

        List<BlockBusinessDivisionCreatedAt> rows = blockRepository.findBusinessDivisionAndCreatedAtBetween(
                buckets.get(0).start(), buckets.get(buckets.size() - 1).end());

        List<TrendBucketResponse> items = buckets.stream()
                .map(bucket -> toBucketResponse(bucket, rows))
                .toList();

        return new DashboardTrendsResponse(items);
    }

    private TrendBucketResponse toBucketResponse(Bucket bucket, List<BlockBusinessDivisionCreatedAt> rows) {
        Map<BusinessDivision, Long> counts = rows.stream()
                .filter(row -> !row.createdAt().isBefore(bucket.start()) && row.createdAt().isBefore(bucket.end()))
                .collect(Collectors.groupingBy(BlockBusinessDivisionCreatedAt::businessDivision, Collectors.counting()));

        List<CategoryCountResponse> categories = Arrays.stream(BusinessDivision.values())
                .map(division -> new CategoryCountResponse(division, counts.getOrDefault(division, 0L)))
                .toList();

        return new TrendBucketResponse(bucket.label(), categories);
    }

    /** 이번 주를 포함해 최근 4주, 오래된 것부터. 월요일 시작. */
    private List<Bucket> weeklyBuckets() {
        LocalDate today = LocalDate.now(KST);
        LocalDate thisWeekMonday = today.minusDays(today.getDayOfWeek().getValue() - 1L);

        List<Bucket> buckets = new ArrayList<>();
        for (int i = WEEKLY_BUCKET_COUNT - 1; i >= 0; i--) {
            LocalDate weekStart = thisWeekMonday.minusWeeks(i);
            LocalDate weekEnd = weekStart.plusWeeks(1);
            int weekOfMonth = ((weekStart.getDayOfMonth() - 1) / 7) + 1;
            String label = weekStart.getMonthValue() + "월 " + weekOfMonth + "째주";
            buckets.add(new Bucket(label, toInstant(weekStart), toInstant(weekEnd)));
        }
        return buckets;
    }

    /** 오늘을 포함해 최근 7일, 오래된 것부터. */
    private List<Bucket> dailyBuckets() {
        LocalDate today = LocalDate.now(KST);

        List<Bucket> buckets = new ArrayList<>();
        for (int i = DAILY_BUCKET_COUNT - 1; i >= 0; i--) {
            LocalDate day = today.minusDays(i);
            String label = day.getMonthValue() + "월 " + day.getDayOfMonth() + "일";
            buckets.add(new Bucket(label, toInstant(day), toInstant(day.plusDays(1))));
        }
        return buckets;
    }

    private Instant toInstant(LocalDate date) {
        return date.atStartOfDay(KST).toInstant();
    }

    private record Bucket(String label, Instant start, Instant end) {
    }
}
