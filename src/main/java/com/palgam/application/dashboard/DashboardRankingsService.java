package com.palgam.application.dashboard;

import com.palgam.api.dashboard.dto.DashboardRankingsResponse;
import com.palgam.api.dashboard.dto.KeywordRankingItemResponse;
import com.palgam.domain.collection.BlockRepository;
import com.palgam.domain.collection.KeywordCount;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 대시보드 "주요 키워드 순위". 전체 Block.keywords 등장 횟수 상위 8개.
 * {@code docs/specs/dashboard-rankings.md} 참고.
 */
@Service
@Transactional(readOnly = true)
public class DashboardRankingsService {

    private static final int TOP_N = 8;

    private final BlockRepository blockRepository;

    public DashboardRankingsService(BlockRepository blockRepository) {
        this.blockRepository = blockRepository;
    }

    public DashboardRankingsResponse getKeywordRankings() {
        List<KeywordCount> topKeywords = blockRepository.findTopKeywords(TOP_N);

        List<KeywordRankingItemResponse> items = new ArrayList<>();
        for (int i = 0; i < topKeywords.size(); i++) {
            KeywordCount row = topKeywords.get(i);
            items.add(new KeywordRankingItemResponse(i + 1, row.getName(), row.getCount()));
        }

        return new DashboardRankingsResponse(items);
    }
}
