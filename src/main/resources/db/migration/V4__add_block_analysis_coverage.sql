-- 블록 조회 API: 부분 점수와 완결 점수를 구분하기 위한 coverage 컬럼.
-- See docs/specs/blocks-api.md.
--
-- overall_score는 5축 전체가 아니라 "측정된 축"만으로 계산한다. 미측정 축은 0으로
-- 치환하지 않고 분자와 분모 양쪽에서 빠진다. coverage는 그때 실제로 계산에 들어간
-- 축 가중치의 합이며, 이 값이 없으면 부분 점수를 완결된 사업성 점수와 구분할 수 없다.
--
-- 기존 행은 계산 근거를 소급할 수 없으므로 NULL로 남긴다. NULL은 "아직 모름"이고,
-- 조회 시 완결(SCORED)로 취급하지 않는다.

ALTER TABLE block_analysis
    ADD COLUMN coverage NUMERIC(3, 2);

ALTER TABLE block_analysis
    ADD CONSTRAINT ck_block_analysis_coverage CHECK (
        coverage IS NULL OR (coverage >= 0 AND coverage <= 1)
    );
