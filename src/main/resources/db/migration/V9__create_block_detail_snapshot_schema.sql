-- 블록 상세 프로토타입의 버전별 산출물 저장 계약.
--
-- PALGAM-AI가 점수와 근거를 산출해 저장하고 Spring은 최신 version을 조회만 한다.
-- 기존 block_analysis.overall_score는 5축 조사 우선순위 점수이므로, E5/M/O 평균인
-- 신규 overall_score와 섞거나 덮어쓰지 않는다.

CREATE TABLE block_detail_snapshot (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    block_id BIGINT NOT NULL,
    version INTEGER NOT NULL,
    formula_version VARCHAR(100) NOT NULL,
    dataset_version VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    status_reason TEXT,
    overall_score NUMERIC(5, 2),
    overall_summary TEXT,
    customer_evidence_score NUMERIC(5, 2),
    market_score NUMERIC(5, 2),
    market_size_relative_score NUMERIC(9, 6),
    recent_growth_relative_score NUMERIC(9, 6),
    forecast_growth_relative_score NUMERIC(9, 6),
    fit_score NUMERIC(9, 6),
    competition_gap_score NUMERIC(9, 6),
    lg_opportunity_score NUMERIC(5, 2),
    technology_fit_score NUMERIC(5, 2),
    customer_channel_fit_score NUMERIC(5, 2),
    portfolio_fit_score NUMERIC(5, 2),
    market_name VARCHAR(200),
    market_scope TEXT,
    current_size_year INTEGER,
    current_size_value NUMERIC(20, 4),
    current_size_unit VARCHAR(50),
    historical_cagr NUMERIC(9, 4),
    historical_cagr_note TEXT,
    recent_growth NUMERIC(9, 4),
    recent_growth_period VARCHAR(100),
    forecast_cagr NUMERIC(9, 4),
    market_source_name VARCHAR(500),
    market_source_url TEXT,
    judgment TEXT,
    business TEXT,
    customer_task TEXT,
    product_gap TEXT,
    competitor_activity TEXT,
    channels JSONB NOT NULL DEFAULT '[]'::jsonb,
    related_products JSONB NOT NULL DEFAULT '[]'::jsonb,
    related_technologies JSONB NOT NULL DEFAULT '[]'::jsonb,
    internal_checks JSONB NOT NULL DEFAULT '{}'::jsonb,
    analyzed_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_block_detail_snapshot PRIMARY KEY (id),
    CONSTRAINT fk_block_detail_snapshot_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT uq_block_detail_snapshot_block_version UNIQUE (block_id, version),
    CONSTRAINT ck_block_detail_snapshot_version CHECK (version >= 1),
    CONSTRAINT ck_block_detail_snapshot_status CHECK (
        status IN ('PENDING', 'PARTIAL', 'READY', 'NOT_COMPARABLE')
    ),
    CONSTRAINT ck_block_detail_snapshot_score_ranges CHECK (
        (overall_score IS NULL OR overall_score BETWEEN 0 AND 100)
        AND (customer_evidence_score IS NULL OR customer_evidence_score BETWEEN 0 AND 100)
        AND (market_score IS NULL OR market_score BETWEEN 0 AND 100)
        AND (market_size_relative_score IS NULL OR market_size_relative_score BETWEEN 0 AND 100)
        AND (recent_growth_relative_score IS NULL OR recent_growth_relative_score BETWEEN 0 AND 100)
        AND (forecast_growth_relative_score IS NULL OR forecast_growth_relative_score BETWEEN 0 AND 100)
        AND (fit_score IS NULL OR fit_score BETWEEN 0 AND 100)
        AND (competition_gap_score IS NULL OR competition_gap_score BETWEEN 0 AND 100)
        AND (lg_opportunity_score IS NULL OR lg_opportunity_score BETWEEN 0 AND 100)
        AND (technology_fit_score IS NULL OR technology_fit_score BETWEEN 0 AND 100)
        AND (customer_channel_fit_score IS NULL OR customer_channel_fit_score BETWEEN 0 AND 100)
        AND (portfolio_fit_score IS NULL OR portfolio_fit_score BETWEEN 0 AND 100)
    ),
    CONSTRAINT ck_block_detail_snapshot_ready CHECK (
        status <> 'READY'
        OR (
            customer_evidence_score IS NOT NULL
            AND market_score IS NOT NULL
            AND market_size_relative_score IS NOT NULL
            AND recent_growth_relative_score IS NOT NULL
            AND forecast_growth_relative_score IS NOT NULL
            AND fit_score IS NOT NULL
            AND technology_fit_score IS NOT NULL
            AND customer_channel_fit_score IS NOT NULL
            AND portfolio_fit_score IS NOT NULL
            AND competition_gap_score IS NOT NULL
            AND lg_opportunity_score IS NOT NULL
            AND overall_score IS NOT NULL
        )
    ),
    CONSTRAINT ck_block_detail_snapshot_pending CHECK (
        status <> 'PENDING'
        OR (
            overall_score IS NULL
            AND customer_evidence_score IS NULL
            AND market_score IS NULL
            AND fit_score IS NULL
            AND competition_gap_score IS NULL
            AND lg_opportunity_score IS NULL
        )
    ),
    CONSTRAINT ck_block_detail_snapshot_partial CHECK (
        status <> 'PARTIAL' OR overall_score IS NULL
    ),
    CONSTRAINT ck_block_detail_snapshot_not_comparable CHECK (
        status <> 'NOT_COMPARABLE'
        OR (
            competition_gap_score IS NULL
            AND lg_opportunity_score IS NULL
            AND overall_score IS NULL
            AND status_reason IS NOT NULL
            AND btrim(status_reason) <> ''
            AND internal_checks ? 'competitorComparison'
        )
    ),
    CONSTRAINT ck_block_detail_snapshot_historical_cagr_note CHECK (
        historical_cagr IS NOT NULL
        OR (
            historical_cagr_note IS NOT NULL
            AND btrim(historical_cagr_note) <> ''
        )
    ),
    CONSTRAINT ck_block_detail_snapshot_current_size CHECK (
        (current_size_year IS NULL AND current_size_value IS NULL AND current_size_unit IS NULL)
        OR (
            current_size_year IS NOT NULL
            AND current_size_value IS NOT NULL
            AND current_size_value >= 0
            AND current_size_unit IS NOT NULL
            AND btrim(current_size_unit) <> ''
        )
    ),
    CONSTRAINT ck_block_detail_snapshot_market_source CHECK (
        (market_source_name IS NULL AND market_source_url IS NULL)
        OR (market_source_name IS NOT NULL AND market_source_url IS NOT NULL)
    ),
    CONSTRAINT ck_block_detail_snapshot_market_inputs CHECK (
        (
            market_size_relative_score IS NOT NULL
            AND recent_growth_relative_score IS NOT NULL
            AND forecast_growth_relative_score IS NOT NULL
        )
        OR market_score IS NULL
    ),
    CONSTRAINT ck_block_detail_snapshot_fit_inputs CHECK (
        (
            technology_fit_score IS NOT NULL
            AND customer_channel_fit_score IS NOT NULL
            AND portfolio_fit_score IS NOT NULL
        )
        OR fit_score IS NULL
    ),
    CONSTRAINT ck_block_detail_snapshot_opportunity_inputs CHECK (
        (fit_score IS NOT NULL AND competition_gap_score IS NOT NULL)
        OR lg_opportunity_score IS NULL
    ),
    CONSTRAINT ck_block_detail_snapshot_overall_inputs CHECK (
        (
            customer_evidence_score IS NOT NULL
            AND market_score IS NOT NULL
            AND lg_opportunity_score IS NOT NULL
        )
        OR overall_score IS NULL
    ),
    CONSTRAINT ck_block_detail_snapshot_channels CHECK (jsonb_typeof(channels) = 'array'),
    CONSTRAINT ck_block_detail_snapshot_related_products CHECK (jsonb_typeof(related_products) = 'array'),
    CONSTRAINT ck_block_detail_snapshot_related_technologies CHECK (
        jsonb_typeof(related_technologies) = 'array'
    ),
    CONSTRAINT ck_block_detail_snapshot_internal_checks CHECK (jsonb_typeof(internal_checks) = 'object')
);

CREATE TABLE block_customer_evidence_axis (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    display_order SMALLINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    score NUMERIC(5, 2) NOT NULL,
    reason TEXT NOT NULL,
    tone VARCHAR(30) NOT NULL,
    CONSTRAINT pk_block_customer_evidence_axis PRIMARY KEY (id),
    CONSTRAINT fk_block_customer_evidence_axis_snapshot
        FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_customer_evidence_axis_snapshot_name UNIQUE (snapshot_id, name),
    CONSTRAINT uq_block_customer_evidence_axis_snapshot_order UNIQUE (snapshot_id, display_order),
    CONSTRAINT ck_block_customer_evidence_axis_order CHECK (display_order BETWEEN 1 AND 5),
    CONSTRAINT ck_block_customer_evidence_axis_score CHECK (score BETWEEN 0 AND 100)
);

CREATE TABLE block_customer_evidence (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    display_order INTEGER NOT NULL,
    title VARCHAR(500) NOT NULL,
    evidence_date DATE,
    summary TEXT NOT NULL,
    url TEXT NOT NULL,
    CONSTRAINT pk_block_customer_evidence PRIMARY KEY (id),
    CONSTRAINT fk_block_customer_evidence_snapshot
        FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_customer_evidence_snapshot_order UNIQUE (snapshot_id, display_order),
    CONSTRAINT ck_block_customer_evidence_order CHECK (display_order >= 1)
);

CREATE TABLE block_market_series (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    display_order INTEGER NOT NULL,
    series_year INTEGER NOT NULL,
    value NUMERIC(20, 4) NOT NULL,
    unit VARCHAR(50) NOT NULL,
    CONSTRAINT pk_block_market_series PRIMARY KEY (id),
    CONSTRAINT fk_block_market_series_snapshot
        FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_market_series_snapshot_year_unit UNIQUE (snapshot_id, series_year, unit),
    CONSTRAINT uq_block_market_series_snapshot_order UNIQUE (snapshot_id, display_order),
    CONSTRAINT ck_block_market_series_order CHECK (display_order >= 1),
    CONSTRAINT ck_block_market_series_value CHECK (value >= 0)
);

CREATE UNIQUE INDEX uq_block_customer_evidence_snapshot_url
    ON block_customer_evidence (snapshot_id, md5(url));
CREATE INDEX idx_block_detail_snapshot_block_version
    ON block_detail_snapshot (block_id, version DESC);
CREATE INDEX idx_block_detail_snapshot_dataset_status
    ON block_detail_snapshot (dataset_version, status);
CREATE INDEX idx_block_detail_snapshot_analyzed_at
    ON block_detail_snapshot (analyzed_at DESC);
CREATE INDEX idx_block_customer_evidence_axis_snapshot
    ON block_customer_evidence_axis (snapshot_id, display_order);
CREATE INDEX idx_block_customer_evidence_snapshot
    ON block_customer_evidence (snapshot_id, display_order);
CREATE INDEX idx_block_market_series_snapshot
    ON block_market_series (snapshot_id, display_order);

-- READY의 "정확히 5축"은 여러 행을 보는 규칙이라 CHECK로 표현할 수 없다. AI 적재기는
-- 트랜잭션 COMMIT 직전에 이 함수를 호출하며, 누락이나 중복이 있으면 적재를 중단한다.
--
--   SELECT assert_block_detail_snapshot_complete();
CREATE FUNCTION assert_block_detail_snapshot_complete() RETURNS void AS $$
DECLARE
    violations INT;
BEGIN
    SELECT COUNT(*) INTO violations
    FROM block_detail_snapshot snapshot
    WHERE snapshot.status = 'READY'
      AND (
          SELECT COUNT(*)
          FROM block_customer_evidence_axis axis
          WHERE axis.snapshot_id = snapshot.id
      ) <> 5;

    IF violations > 0 THEN
        RAISE EXCEPTION '고객 근거 5축이 완결되지 않은 READY 상세 스냅샷 %건이 있다', violations;
    END IF;
END;
$$ LANGUAGE plpgsql;
