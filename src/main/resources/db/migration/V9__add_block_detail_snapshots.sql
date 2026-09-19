-- Versioned detail-evaluation output owned by the Python pipeline.  This is deliberately
-- separate from block_analysis: its Overall score has a different formula and status contract.
CREATE TABLE block_detail_snapshot (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    block_id BIGINT NOT NULL,
    version INT NOT NULL,
    formula_version VARCHAR(100) NOT NULL,
    dataset_version VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    status_reason TEXT,
    overall_score NUMERIC(5, 2),
    overall_summary TEXT,
    customer_evidence_score NUMERIC(5, 2),
    market_score NUMERIC(5, 2),
    fit_score NUMERIC(5, 2),
    competition_gap_score NUMERIC(5, 2),
    lg_opportunity_score NUMERIC(5, 2),
    technology_fit_score NUMERIC(5, 2),
    customer_channel_fit_score NUMERIC(5, 2),
    portfolio_fit_score NUMERIC(5, 2),
    market_name TEXT,
    market_scope TEXT,
    current_size_year INT,
    current_size_value NUMERIC,
    current_size_unit VARCHAR(100),
    historical_cagr NUMERIC(8, 4),
    historical_cagr_note TEXT,
    recent_growth NUMERIC(8, 4),
    recent_growth_period VARCHAR(100),
    forecast_cagr NUMERIC(8, 4),
    market_source_name TEXT,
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
    CONSTRAINT ck_block_detail_snapshot_status CHECK (status IN ('PENDING', 'PARTIAL', 'READY', 'NOT_COMPARABLE')),
    CONSTRAINT ck_block_detail_snapshot_scores CHECK (
        (overall_score IS NULL OR overall_score BETWEEN 0 AND 100) AND
        (customer_evidence_score IS NULL OR customer_evidence_score BETWEEN 0 AND 100) AND
        (market_score IS NULL OR market_score BETWEEN 0 AND 100) AND
        (fit_score IS NULL OR fit_score BETWEEN 0 AND 100) AND
        (competition_gap_score IS NULL OR competition_gap_score BETWEEN 0 AND 100) AND
        (lg_opportunity_score IS NULL OR lg_opportunity_score BETWEEN 0 AND 100) AND
        (technology_fit_score IS NULL OR technology_fit_score BETWEEN 0 AND 100) AND
        (customer_channel_fit_score IS NULL OR customer_channel_fit_score BETWEEN 0 AND 100) AND
        (portfolio_fit_score IS NULL OR portfolio_fit_score BETWEEN 0 AND 100)
    ),
    CONSTRAINT ck_block_detail_snapshot_json_shapes CHECK (
        jsonb_typeof(channels) = 'array' AND jsonb_typeof(related_products) = 'array' AND
        jsonb_typeof(related_technologies) = 'array' AND jsonb_typeof(internal_checks) = 'object'
    ),
    CONSTRAINT ck_block_detail_snapshot_historical_cagr CHECK (
        historical_cagr IS NOT NULL OR length(btrim(coalesce(historical_cagr_note, ''))) > 0
    ),
    CONSTRAINT ck_block_detail_snapshot_not_comparable CHECK (
        status <> 'NOT_COMPARABLE' OR (
            competition_gap_score IS NULL AND lg_opportunity_score IS NULL AND overall_score IS NULL AND
            length(btrim(coalesce(status_reason, ''))) > 0
        )
    ),
    CONSTRAINT ck_block_detail_snapshot_ready CHECK (
        status <> 'READY' OR (
            customer_evidence_score IS NOT NULL AND market_score IS NOT NULL AND fit_score IS NOT NULL AND
            competition_gap_score IS NOT NULL AND lg_opportunity_score IS NOT NULL AND overall_score IS NOT NULL
        )
    )
);

CREATE TABLE block_customer_evidence_axis (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    display_order SMALLINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    score NUMERIC(5, 2) NOT NULL,
    reason TEXT,
    tone VARCHAR(30),
    CONSTRAINT pk_block_customer_evidence_axis PRIMARY KEY (id),
    CONSTRAINT fk_block_customer_evidence_axis_snapshot FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_customer_evidence_axis_name UNIQUE (snapshot_id, name),
    CONSTRAINT uq_block_customer_evidence_axis_order UNIQUE (snapshot_id, display_order),
    CONSTRAINT ck_block_customer_evidence_axis_order CHECK (display_order BETWEEN 1 AND 5),
    CONSTRAINT ck_block_customer_evidence_axis_score CHECK (score BETWEEN 0 AND 100)
);

CREATE TABLE block_customer_evidence (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    display_order INT NOT NULL,
    title TEXT NOT NULL,
    evidence_date DATE,
    summary TEXT,
    url TEXT NOT NULL,
    CONSTRAINT pk_block_customer_evidence PRIMARY KEY (id),
    CONSTRAINT fk_block_customer_evidence_snapshot FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_customer_evidence_order UNIQUE (snapshot_id, display_order)
);

CREATE TABLE block_market_series (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    series_year INT NOT NULL,
    value NUMERIC NOT NULL,
    unit VARCHAR(100) NOT NULL,
    display_order INT NOT NULL,
    CONSTRAINT pk_block_market_series PRIMARY KEY (id),
    CONSTRAINT fk_block_market_series_snapshot FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_market_series_year_unit UNIQUE (snapshot_id, series_year, unit),
    CONSTRAINT uq_block_market_series_order UNIQUE (snapshot_id, display_order)
);

CREATE INDEX idx_block_detail_snapshot_latest ON block_detail_snapshot (block_id, version DESC);
CREATE INDEX idx_block_detail_snapshot_dataset_status ON block_detail_snapshot (dataset_version, status);
CREATE INDEX idx_block_detail_snapshot_analyzed_at ON block_detail_snapshot (analyzed_at DESC);
CREATE INDEX idx_block_customer_evidence_axis_snapshot ON block_customer_evidence_axis (snapshot_id, display_order);
CREATE INDEX idx_block_customer_evidence_snapshot ON block_customer_evidence (snapshot_id, display_order);
CREATE UNIQUE INDEX uq_block_customer_evidence_snapshot_url_md5 ON block_customer_evidence (snapshot_id, md5(url));
CREATE INDEX idx_block_market_series_snapshot ON block_market_series (snapshot_id, display_order);

-- Row counts cannot be expressed by a CHECK. The AI loader calls this immediately before
-- committing a READY batch so an incomplete five-axis snapshot is never exposed.
CREATE FUNCTION assert_block_detail_ready_axes() RETURNS void
LANGUAGE plpgsql AS $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM block_detail_snapshot snapshot
        LEFT JOIN block_customer_evidence_axis axis ON axis.snapshot_id = snapshot.id
        WHERE snapshot.status = 'READY'
        GROUP BY snapshot.id
        HAVING count(axis.id) <> 5
    ) THEN
        RAISE EXCEPTION 'READY block_detail_snapshot must have exactly five customer evidence axes';
    END IF;
END;
$$;
