-- 3C 경쟁 포지셔닝 좌표 저장 계약.
--
-- 산식·상태 어휘·필드 의미의 정본은 PALGAM-AI docs/specs/competitive-positioning.md다.
-- 이 저장소는 DDL과 조회만 소유하며 산식을 재정의하지 않는다.
--
-- positioning_map / positioning_map_block은 "사용자가 고른 Block의 저장 좌표"다.
-- 3C 계산 결과는 책임이 다르므로 섞지 않고 competitive_ 접두사로 분리한다.
-- 좌표는 block_analysis.overall_score나 5축 점수에 합산하지 않는다.

-- 실행 헤더. 산식 버전·비교군 버전·정규화 상한은 실행 단위로 하나다. 좌표 행마다
-- 복제하면 같은 실행 안에서 값이 어긋날 수 있다. 상한을 남기지 않으면 P95가
-- 배치마다 바뀌어 과거 좌표를 재현할 수 없다.
CREATE TABLE competitive_positioning_run (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    run_key VARCHAR(100) NOT NULL,
    formula_version VARCHAR(100) NOT NULL,
    competitor_set_version VARCHAR(100) NOT NULL,
    query_version VARCHAR(100) NOT NULL,
    news_attribution VARCHAR(10) NOT NULL,
    basis JSONB NOT NULL DEFAULT '[]'::jsonb,
    basis_weight NUMERIC(3, 2) NOT NULL,
    scale_patent NUMERIC(12, 4),
    scale_news NUMERIC(12, 4),
    minimum_market_activity NUMERIC(5, 2) NOT NULL,
    generated_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_competitive_positioning_run PRIMARY KEY (id),
    CONSTRAINT uq_competitive_positioning_run_key UNIQUE (run_key),
    CONSTRAINT ck_competitive_positioning_run_news_attribution CHECK (
        news_attribution IN ('STRICT', 'TOKEN', 'LOOSE')
    ),
    -- basis는 지표 코드 배열이다. 목록 밖 코드가 들어오면 어떤 축을 뺐는지 알 수 없고,
    -- 빈 배열은 아무것도 측정하지 않은 실행이라 좌표가 성립하지 않는다.
    CONSTRAINT ck_competitive_positioning_run_basis CHECK (
        jsonb_typeof(basis) = 'array'
        AND jsonb_array_length(basis) >= 1
        AND basis <@ '["PATENT", "PRODUCT", "NEWS"]'::jsonb
    ),
    CONSTRAINT ck_competitive_positioning_run_basis_weight CHECK (
        basis_weight > 0 AND basis_weight <= 1
    ),
    CONSTRAINT ck_competitive_positioning_run_scale_patent CHECK (
        scale_patent IS NULL OR scale_patent > 0
    ),
    CONSTRAINT ck_competitive_positioning_run_scale_news CHECK (
        scale_news IS NULL OR scale_news > 0
    ),
    CONSTRAINT ck_competitive_positioning_run_minimum_market_activity CHECK (
        minimum_market_activity >= 0 AND minimum_market_activity <= 100
    )
);

-- 회사 기준 정보. company_key는 설정과 관측이 공유하는 안정 키이며 표시명이 아니다.
-- 뉴스 별칭과 특허 출원인 별칭은 같지 않으므로 분리해 보존한다.
CREATE TABLE competitive_company (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    company_key VARCHAR(100) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    is_lg BOOLEAN NOT NULL,
    news_aliases JSONB NOT NULL DEFAULT '[]'::jsonb,
    patent_aliases JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_competitive_company PRIMARY KEY (id),
    CONSTRAINT uq_competitive_company_key UNIQUE (company_key),
    CONSTRAINT ck_competitive_company_news_aliases CHECK (jsonb_typeof(news_aliases) = 'array'),
    CONSTRAINT ck_competitive_company_patent_aliases CHECK (jsonb_typeof(patent_aliases) = 'array')
);

-- 지표별 원시 관측.
--
-- query_tier가 유일 키에 들어가는 이유가 있다. 뉴스는 X축에 카테고리 질의를,
-- Y축에 기능 질의를 쓰며 두 질의는 문자열도 건수도 다르다. 한 행으로 합치면
-- 질의 문자열이 하나만 남아 좌표를 재현할 수 없다. 특허·제품은 질의 계층이
-- 없으므로 CATEGORY 한 행만 가진다.
CREATE TABLE competitive_observation (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    run_id BIGINT NOT NULL,
    block_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    metric VARCHAR(10) NOT NULL,
    query_tier VARCHAR(10) NOT NULL,
    value INTEGER,
    status VARCHAR(20) NOT NULL,
    window_start TIMESTAMPTZ,
    window_end TIMESTAMPTZ,
    query_string TEXT NOT NULL,
    collected_at TIMESTAMPTZ NOT NULL,
    dedup_method VARCHAR(50),
    row_count_raw INTEGER,
    CONSTRAINT pk_competitive_observation PRIMARY KEY (id),
    CONSTRAINT fk_competitive_observation_run
        FOREIGN KEY (run_id) REFERENCES competitive_positioning_run (id),
    CONSTRAINT fk_competitive_observation_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT fk_competitive_observation_company
        FOREIGN KEY (company_id) REFERENCES competitive_company (id),
    CONSTRAINT uq_competitive_observation_run_block_company_metric_tier
        UNIQUE (run_id, block_id, company_id, metric, query_tier),
    CONSTRAINT ck_competitive_observation_metric CHECK (
        metric IN ('PATENT', 'PRODUCT', 'NEWS')
    ),
    CONSTRAINT ck_competitive_observation_query_tier CHECK (
        query_tier IN ('CATEGORY', 'FEATURE')
        AND (metric = 'NEWS' OR query_tier = 'CATEGORY')
    ),
    CONSTRAINT ck_competitive_observation_status CHECK (
        status IN (
            'COLLECTED', 'EMPTY', 'PARTIAL', 'NOT_CONFIGURED', 'AUTH_REQUIRED',
            'RATE_LIMITED', 'ACCESS_BLOCKED', 'FAILED', 'ALIAS_UNVERIFIED'
        )
    ),
    -- value가 NULL인 것은 0이 아니라 모름이다. 비수집 상태가 숫자를 갖지 못하게
    -- 막아야 집계 분모에 0으로 섞이지 않는다.
    --
    -- COLLECTED도 0을 가질 수 있다. 원문은 잡혔으나 회사 귀속 규칙을 적용한 결과가
    -- 0건인 관측이 실제로 존재한다. 이는 측정된 0이며 미수집이 아니므로 막지 않는다.
    -- EMPTY는 질의·기간 기준 0건이다. 둘 다 측정된 0이고, 비수집 상태의 NULL과 다르다.
    CONSTRAINT ck_competitive_observation_value CHECK (
        (status = 'COLLECTED' AND value IS NOT NULL AND value >= 0)
        OR (status = 'EMPTY' AND value = 0)
        OR (status NOT IN ('COLLECTED', 'EMPTY') AND value IS NULL)
    ),
    -- 제품 관측은 공식 라인업 존재 여부이며 건수가 아니다.
    CONSTRAINT ck_competitive_observation_product_value CHECK (
        metric <> 'PRODUCT' OR value IS NULL OR value IN (0, 1)
    ),
    -- 수집에 성공한 관측은 기간과 중복 제거 기준 없이 재현되지 않는다.
    CONSTRAINT ck_competitive_observation_window CHECK (
        status NOT IN ('COLLECTED', 'EMPTY')
        OR (window_start IS NOT NULL AND window_end IS NOT NULL AND window_end > window_start)
    ),
    CONSTRAINT ck_competitive_observation_dedup_method CHECK (
        status NOT IN ('COLLECTED', 'EMPTY') OR dedup_method IS NOT NULL
    ),
    -- 중복 제거 전 행 수가 제거 후 값보다 작을 수 없다.
    CONSTRAINT ck_competitive_observation_row_count_raw CHECK (
        row_count_raw IS NULL
        OR (row_count_raw >= 0 AND (value IS NULL OR row_count_raw >= value))
    )
);

-- 관측 근거. 제품 관측 1은 OFFICIAL_PRODUCT 근거 URL 없이 저장할 수 없다.
-- 이 규칙은 행 사이의 관계라 CHECK로 표현되지 않는다. 적재 트랜잭션의 검증문과
-- 조회 테스트가 함께 강제한다.
CREATE TABLE competitive_observation_evidence (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    observation_id BIGINT NOT NULL,
    evidence_type VARCHAR(20) NOT NULL,
    url TEXT NOT NULL,
    captured_at TIMESTAMPTZ NOT NULL,
    note TEXT,
    CONSTRAINT pk_competitive_observation_evidence PRIMARY KEY (id),
    CONSTRAINT fk_competitive_observation_evidence_observation
        FOREIGN KEY (observation_id) REFERENCES competitive_observation (id),
    CONSTRAINT ck_competitive_observation_evidence_type CHECK (
        evidence_type IN ('OFFICIAL_PRODUCT', 'NEWS_ARTICLE', 'PATENT_SEARCH')
    )
);

-- 실행별 계산 결과. Block당 실행당 한 행이며 재적재해도 행이 늘지 않는다.
CREATE TABLE competitive_positioning_coordinate (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    run_id BIGINT NOT NULL,
    block_id BIGINT NOT NULL,
    patent_activity NUMERIC(5, 2),
    product_activity NUMERIC(5, 2),
    news_activity NUMERIC(5, 2),
    patent_gap NUMERIC(5, 4),
    product_gap NUMERIC(5, 4),
    news_gap NUMERIC(5, 4),
    market_activity_x NUMERIC(5, 2),
    lg_deficit_y NUMERIC(5, 2),
    status VARCHAR(20) NOT NULL,
    reason TEXT,
    scope_rationale TEXT,
    CONSTRAINT pk_competitive_positioning_coordinate PRIMARY KEY (id),
    CONSTRAINT fk_competitive_positioning_coordinate_run
        FOREIGN KEY (run_id) REFERENCES competitive_positioning_run (id),
    CONSTRAINT fk_competitive_positioning_coordinate_block
        FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT uq_competitive_positioning_coordinate_run_block UNIQUE (run_id, block_id),
    CONSTRAINT ck_competitive_positioning_coordinate_status CHECK (
        status IN (
            'READY', 'READY_PARTIAL_BASIS', 'PARTIAL',
            'LOW_ACTIVITY', 'OUT_OF_SCOPE', 'NOT_COMPARABLE'
        )
    ),
    CONSTRAINT ck_competitive_positioning_coordinate_activity CHECK (
        (patent_activity IS NULL OR (patent_activity >= 0 AND patent_activity <= 100))
        AND (product_activity IS NULL OR (product_activity >= 0 AND product_activity <= 100))
        AND (news_activity IS NULL OR (news_activity >= 0 AND news_activity <= 100))
    ),
    CONSTRAINT ck_competitive_positioning_coordinate_gap CHECK (
        (patent_gap IS NULL OR (patent_gap >= 0 AND patent_gap <= 1))
        AND (product_gap IS NULL OR (product_gap >= 0 AND product_gap <= 1))
        AND (news_gap IS NULL OR (news_gap >= 0 AND news_gap <= 1))
    ),
    CONSTRAINT ck_competitive_positioning_coordinate_axis CHECK (
        (market_activity_x IS NULL OR (market_activity_x >= 0 AND market_activity_x <= 100))
        AND (lg_deficit_y IS NULL OR (lg_deficit_y >= 0 AND lg_deficit_y <= 100))
    ),
    -- 상태와 좌표 유무를 일치시킨다. 좌표를 만들 수 없다고 판정한 행이 숫자를
    -- 들고 있으면 화면이 그 값을 지도에 그린다.
    -- LOW_ACTIVITY는 X만 유효하다. 시장 미형성이지 LG 결핍이 아니다.
    CONSTRAINT ck_competitive_positioning_coordinate_status_axis CHECK (
        (status IN ('READY', 'READY_PARTIAL_BASIS') AND market_activity_x IS NOT NULL)
        OR (status = 'LOW_ACTIVITY' AND market_activity_x IS NOT NULL AND lg_deficit_y IS NULL)
        OR (
            status IN ('PARTIAL', 'OUT_OF_SCOPE', 'NOT_COMPARABLE')
            AND market_activity_x IS NULL
            AND lg_deficit_y IS NULL
        )
    )
);

-- url이 TEXT라 btree 엔트리 상한을 넘길 수 있어 원문 대신 digest를 인덱싱한다.
CREATE UNIQUE INDEX uq_competitive_observation_evidence_observation_type_url
    ON competitive_observation_evidence (observation_id, evidence_type, md5(url));

-- 제품 관측 계약을 DB가 거부할 수 있게 만든다.
--
-- "제품 관측 1은 OFFICIAL_PRODUCT 근거 없이 저장하지 않는다"는 행 사이의 관계라 CHECK로
-- 표현되지 않는다. 적재기가 알아서 확인하기를 기대하면 규칙이 적재기 구현에 흩어지고,
-- 확인을 빠뜨린 적재가 조용히 커밋된다. 그래서 검증을 스키마 쪽에 두고, 적재 트랜잭션은
-- COMMIT 직전에 이 함수를 호출한다. 위반이 있으면 예외가 나서 트랜잭션이 중단된다.
--
--   SELECT assert_competitive_product_evidence();
CREATE FUNCTION assert_competitive_product_evidence() RETURNS void AS $$
DECLARE
    violations INT;
BEGIN
    SELECT COUNT(*) INTO violations
    FROM competitive_observation o
    WHERE o.metric = 'PRODUCT'
      AND o.value = 1
      AND NOT EXISTS (
          SELECT 1 FROM competitive_observation_evidence e
          WHERE e.observation_id = o.id AND e.evidence_type = 'OFFICIAL_PRODUCT'
      );

    IF violations > 0 THEN
        RAISE EXCEPTION '공식 제품 근거가 없는 제품 관측 %건이 있다', violations;
    END IF;
END;
$$ LANGUAGE plpgsql;

CREATE INDEX idx_competitive_positioning_run_generated_at
    ON competitive_positioning_run (generated_at DESC);
CREATE INDEX idx_competitive_observation_run_block
    ON competitive_observation (run_id, block_id);
CREATE INDEX idx_competitive_observation_company_id
    ON competitive_observation (company_id);
CREATE INDEX idx_competitive_positioning_coordinate_block_id
    ON competitive_positioning_coordinate (block_id);
