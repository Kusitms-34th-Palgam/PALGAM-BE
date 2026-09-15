package com.palgam.application.block;

import com.palgam.domain.analysis.AssessmentStatus;
import com.palgam.domain.analysis.AxisType;
import com.palgam.domain.analysis.BlockAnalysisRepository;
import com.palgam.domain.analysis.BlockAxisAssessmentRepository;
import com.palgam.domain.collection.BlockRepository;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 목록 수준 안내 문구를 만든다.
 *
 * <p>현재 점수는 대부분 일부 축만 측정한 부분 점수다. 그대로 나열하면 화면에서 완결된
 * 사업성 점수처럼 읽히므로, 데이터 전체 상태를 한 문장으로 알린다.
 *
 * <p>조건이 동시에 걸릴 수 있어 우선순위를 두고 가장 먼저 걸리는 하나만 반환한다.
 * 집계 범위는 현재 페이지가 아니라 데이터 전체다 — 페이지를 넘길 때마다 안내가
 * 바뀌면 데이터에 대한 경고가 아니라 페이지에 대한 경고로 읽힌다.
 */
@Component
public class AssessmentNoticeFactory {

    private static final String PARTIAL_COVERAGE_NOTICE =
            "현재 점수는 일부 축만 측정한 조사 우선순위입니다. 완결된 사업성 점수가 아닙니다.";
    private static final String UNASSESSED_AXIS_NOTICE_FORMAT =
            "%s 축은 아직 근거를 수집하지 못했습니다.";
    private static final String MISSING_SCORE_NOTICE =
            "일부 블록은 Pain 근거가 없어 점수를 산출하지 않았습니다.";

    /** 점수 미산출 블록 비율이 이 값 이상이면 안내한다. */
    private static final int MISSING_SCORE_NOTICE_PERCENT = 30;

    private final BlockRepository blockRepository;
    private final BlockAnalysisRepository blockAnalysisRepository;
    private final BlockAxisAssessmentRepository blockAxisAssessmentRepository;

    public AssessmentNoticeFactory(BlockRepository blockRepository,
                                   BlockAnalysisRepository blockAnalysisRepository,
                                   BlockAxisAssessmentRepository blockAxisAssessmentRepository) {
        this.blockRepository = blockRepository;
        this.blockAnalysisRepository = blockAnalysisRepository;
        this.blockAxisAssessmentRepository = blockAxisAssessmentRepository;
    }

    public String create() {
        long totalBlocks = blockRepository.count();
        if (totalBlocks == 0) {
            return null;
        }

        long scoredBlocks = blockAnalysisRepository.countLatestWithScore();
        if (scoredBlocks > 0 && blockAnalysisRepository.countLatestWithFullCoverage() == 0) {
            return PARTIAL_COVERAGE_NOTICE;
        }

        List<AxisType> unassessedAxes = unassessedAxes();
        if (!unassessedAxes.isEmpty()) {
            return UNASSESSED_AXIS_NOTICE_FORMAT.formatted(unassessedAxes.getFirst());
        }

        long blocksWithoutScore = totalBlocks - scoredBlocks;
        if (blocksWithoutScore * 100 >= totalBlocks * MISSING_SCORE_NOTICE_PERCENT) {
            return MISSING_SCORE_NOTICE;
        }
        return null;
    }

    /** 전체 최신 분석에서 한 번도 판정되지 않은 축. 행이 아예 없는 축도 포함한다. */
    private List<AxisType> unassessedAxes() {
        Set<AxisType> assessed = EnumSet.noneOf(AxisType.class);
        assessed.addAll(blockAxisAssessmentRepository
                .findAssessedAxesInLatestAnalyses(AssessmentStatus.UNASSESSED));

        List<AxisType> unassessed = new ArrayList<>();
        for (AxisType axis : AxisType.values()) {
            if (!assessed.contains(axis)) {
                unassessed.add(axis);
            }
        }
        return unassessed;
    }
}
