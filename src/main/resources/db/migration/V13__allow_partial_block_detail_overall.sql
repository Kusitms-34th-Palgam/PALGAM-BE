-- PARTIAL 상세는 측정된 E5, M, O만 평균낸 잠정 Overall을 보존할 수 있다.
-- READY의 완결 입력 검증은 ck_block_detail_snapshot_ready가 계속 소유한다.
ALTER TABLE block_detail_snapshot
    DROP CONSTRAINT IF EXISTS ck_block_detail_snapshot_overall_inputs;

ALTER TABLE block_detail_snapshot
    ADD CONSTRAINT ck_block_detail_snapshot_overall_inputs CHECK (
        overall_score IS NULL OR status IN ('READY', 'PARTIAL')
    );

ALTER TABLE block_detail_snapshot
    DROP CONSTRAINT IF EXISTS ck_block_detail_snapshot_partial;

-- E5의 미확인 축은 0점이 아니라 NULL이다. API 계약도 축 점수의 NULL을 허용한다.
ALTER TABLE block_customer_evidence_axis
    ALTER COLUMN score DROP NOT NULL;
