package com.palgam.application.dashboard;

import com.palgam.api.dashboard.dto.BusinessScope;
import com.palgam.api.dashboard.dto.TopSignalItemResponse;
import com.palgam.api.dashboard.dto.TopSignalsResponse;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.collection.BlockScoreAsOf;
import com.palgam.domain.collection.BlockTopSignalRow;
import com.palgam.domain.common.BusinessDivision;
import com.palgam.domain.user.User;
import com.palgam.domain.user.UserRepository;
import com.palgam.global.error.BusinessException;
import com.palgam.global.error.ErrorCode;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 대시보드 "주목할 시드" 순위. {@code docs/specs/dashboard-top-signals.md} 참고.
 *
 * <p>순위는 오늘 기준 최신 overallScore로만 정한다. {@code scoreChange}는 별도로
 * "정확히 7일 전 시점 기준 최신" 점수와 비교해 계산한다 — 오늘의 순위 산정과
 * 7일 전 대비 증감은 서로 다른 시점의 값을 쓰는 별개의 계산이다.
 */
@Service
@Transactional(readOnly = true)
public class DashboardTopSignalsService {

    private static final int TOP_N = 4;
    private static final Duration SCORE_CHANGE_WINDOW = Duration.ofDays(7);

    private final BlockRepository blockRepository;
    private final UserRepository userRepository;

    public DashboardTopSignalsService(BlockRepository blockRepository, UserRepository userRepository) {
        this.blockRepository = blockRepository;
        this.userRepository = userRepository;
    }

    public TopSignalsResponse getTopSignals(Long userId, BusinessScope businessScope) {
        BusinessDivision businessDivision = resolveBusinessDivision(userId, businessScope);
        if (businessScope == BusinessScope.MY_DIVISION && businessDivision == null) {
            // 소속 사업부가 없는 사용자는 "내 사업부" 기준으로 걸릴 Block이 원천적으로 없다.
            return new TopSignalsResponse(List.of());
        }

        List<BlockTopSignalRow> rows = blockRepository.findTopByLatestOverallScore(
                businessDivision, PageRequest.ofSize(TOP_N));

        Map<Long, BigDecimal> scoresSevenDaysAgo = scoresAsOf(rows, Instant.now().minus(SCORE_CHANGE_WINDOW));

        List<TopSignalItemResponse> items = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            BlockTopSignalRow row = rows.get(i);
            BigDecimal previousScore = scoresSevenDaysAgo.get(row.id());
            BigDecimal scoreChange = previousScore == null ? null : row.overallScore().subtract(previousScore);
            items.add(new TopSignalItemResponse(i + 1, row.id(), row.title(), row.businessDivision(), row.overallScore(), scoreChange));
        }

        return new TopSignalsResponse(items);
    }

    /** {@code businessScope}가 {@code MY_DIVISION}이면 사용자의 소속 사업부, {@code ALL}이면 필터 없음({@code null}). */
    private BusinessDivision resolveBusinessDivision(Long userId, BusinessScope businessScope) {
        if (businessScope == BusinessScope.ALL) {
            return null;
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.RESOURCE_NOT_FOUND));
        return user.getBusinessDivision();
    }

    private Map<Long, BigDecimal> scoresAsOf(List<BlockTopSignalRow> rows, Instant asOf) {
        if (rows.isEmpty()) {
            return Map.of();
        }
        List<Long> blockIds = rows.stream().map(BlockTopSignalRow::id).toList();
        return blockRepository.findLatestScoreAsOf(blockIds, asOf).stream()
                .collect(Collectors.toMap(BlockScoreAsOf::blockId, BlockScoreAsOf::overallScore, (left, right) -> left));
    }
}
