-- 블록 상세 시장 카드의 조사 원시 결과와 UI 표시 계약.
--
-- V9의 market_scope는 자유 서술(예: 글로벌)이고 market_source는 단일 출처라,
-- 시드 제품과 시장 정의의 관계·복수 인용·수집 실패를 재현할 수 없다. V10은
-- PALGAM-AI의 원시 조사 결과를 보존하고 Spring이 성장 변화와 표시 라벨만 계산하게 한다.
-- 기존 V9 스냅샷은 AI가 범위·수집 상태를 판정한 적이 없으므로 NULL(legacy unknown)로
-- 남긴다. Flyway가 DIRECT/COMPLETE 같은 값을 추정해 backfill하지 않는다.

ALTER TABLE block_detail_snapshot
    ADD COLUMN market_taxonomy TEXT,
    ADD COLUMN market_mapping_level VARCHAR(100),
    ADD COLUMN market_mapping_rationale TEXT,
    ADD COLUMN market_scope_type VARCHAR(20),
    ADD COLUMN market_research_status VARCHAR(20),
    ADD COLUMN market_research_status_reason TEXT,
    ADD COLUMN market_geography VARCHAR(100),
    ADD COLUMN market_currency VARCHAR(3),
    ADD COLUMN market_base_year INTEGER,
    ADD COLUMN market_context_missing_reason TEXT,
    ADD COLUMN previous_size_year INTEGER,
    ADD COLUMN previous_size_value NUMERIC(20, 4),
    ADD COLUMN previous_size_unit VARCHAR(50),
    ADD COLUMN previous_size_missing_reason TEXT,
    ADD COLUMN current_size_missing_reason TEXT,
    ADD COLUMN recent_growth_missing_reason TEXT,
    ADD COLUMN forecast_cagr_missing_reason TEXT,
    ADD COLUMN historical_cagr_period_years SMALLINT;

ALTER TABLE block_detail_snapshot
    ADD CONSTRAINT ck_block_detail_snapshot_market_scope_type CHECK (
        market_scope_type IS NULL OR market_scope_type IN ('DIRECT', 'ADJACENT', 'UNRESOLVED')
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_market_research_status CHECK (
        market_research_status IS NULL OR market_research_status IN ('COMPLETE', 'PARTIAL', 'FAILED')
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_market_currency CHECK (
        market_currency IS NULL OR market_currency ~ '^[A-Z]{3}$'
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_market_mapping CHECK (
        market_research_status IS NULL
        OR (
            market_scope_type IS NOT NULL
            AND (
                (market_geography IS NOT NULL AND market_currency IS NOT NULL AND market_base_year IS NOT NULL)
                OR (market_context_missing_reason IS NOT NULL AND btrim(market_context_missing_reason) <> '')
            )
            AND (
                market_research_status = 'FAILED'
                OR (
                    market_taxonomy IS NOT NULL AND btrim(market_taxonomy) <> ''
                    AND market_mapping_level IS NOT NULL AND btrim(market_mapping_level) <> ''
                    AND market_mapping_rationale IS NOT NULL AND btrim(market_mapping_rationale) <> ''
                )
            )
        )
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_market_failed_scope CHECK (
        market_research_status <> 'FAILED' OR market_scope_type = 'UNRESOLVED'
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_market_research_reason CHECK (
        market_research_status IS NULL
        OR market_research_status = 'COMPLETE'
        OR (
            market_research_status_reason IS NOT NULL
            AND btrim(market_research_status_reason) <> ''
        )
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_previous_size CHECK (
        (previous_size_year IS NULL AND previous_size_value IS NULL AND previous_size_unit IS NULL)
        OR (
            previous_size_year IS NOT NULL
            AND previous_size_value IS NOT NULL
            AND previous_size_value >= 0
            AND previous_size_unit IS NOT NULL
            AND btrim(previous_size_unit) <> ''
        )
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_market_missing_reasons CHECK (
        market_research_status IS NULL
        OR (
            (previous_size_value IS NOT NULL OR (previous_size_missing_reason IS NOT NULL AND btrim(previous_size_missing_reason) <> ''))
            AND (current_size_value IS NOT NULL OR (current_size_missing_reason IS NOT NULL AND btrim(current_size_missing_reason) <> ''))
            AND (recent_growth IS NOT NULL OR (recent_growth_missing_reason IS NOT NULL AND btrim(recent_growth_missing_reason) <> ''))
            AND (forecast_cagr IS NOT NULL OR (forecast_cagr_missing_reason IS NOT NULL AND btrim(forecast_cagr_missing_reason) <> ''))
        )
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_historical_cagr_period CHECK (
        historical_cagr IS NULL
        OR (historical_cagr_period_years IS NOT NULL AND historical_cagr_period_years >= 3)
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_market_failed_raw_values CHECK (
        market_research_status <> 'FAILED'
        OR (
            previous_size_value IS NULL
            AND current_size_value IS NULL
            AND historical_cagr IS NULL
            AND recent_growth IS NULL
            AND forecast_cagr IS NULL
        )
    );

CREATE TABLE block_market_citation (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    display_order INTEGER NOT NULL,
    cited_for VARCHAR(30) NOT NULL,
    source_name VARCHAR(500) NOT NULL,
    source_url TEXT NOT NULL,
    citation TEXT NOT NULL,
    captured_at TIMESTAMPTZ,
    CONSTRAINT pk_block_market_citation PRIMARY KEY (id),
    CONSTRAINT fk_block_market_citation_snapshot
        FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_market_citation_snapshot_order UNIQUE (snapshot_id, display_order),
    CONSTRAINT ck_block_market_citation_order CHECK (display_order >= 1),
    CONSTRAINT ck_block_market_citation_cited_for CHECK (
        cited_for IN (
            'SCOPE_MAPPING', 'PREVIOUS_SIZE', 'CURRENT_SIZE',
            'RECENT_GROWTH', 'HISTORICAL_CAGR', 'FORECAST_CAGR'
        )
    )
);

CREATE UNIQUE INDEX uq_block_market_citation_snapshot_metric_url
    ON block_market_citation (snapshot_id, cited_for, md5(source_url));
CREATE INDEX idx_block_market_citation_snapshot
    ON block_market_citation (snapshot_id, display_order);

-- 인용은 부모 행과 자식 행을 함께 봐야 하므로 CHECK로 강제할 수 없다. AI 적재기는
-- 기존 assert_block_detail_snapshot_complete() 다음에 이 함수를 호출한다. PARTIAL은
-- 확보한 실제 관측에만 인용을 요구하며, FAILED는 원시 숫자를 저장하지 못한 상태라
-- 출처 없이 실패 사유를 보존할 수 있다.
--
--   SELECT assert_block_market_research_complete();
CREATE FUNCTION assert_block_market_research_complete() RETURNS void AS $$
DECLARE
    violations INT;
BEGIN
    SELECT COUNT(*) INTO violations
    FROM block_detail_snapshot snapshot
    WHERE snapshot.market_research_status IN ('COMPLETE', 'PARTIAL')
      AND (
          NOT EXISTS (
              SELECT 1 FROM block_market_citation citation
              WHERE citation.snapshot_id = snapshot.id AND citation.cited_for = 'SCOPE_MAPPING'
          )
          OR (snapshot.previous_size_value IS NOT NULL AND NOT EXISTS (
              SELECT 1 FROM block_market_citation citation
              WHERE citation.snapshot_id = snapshot.id AND citation.cited_for = 'PREVIOUS_SIZE'
          ))
          OR (snapshot.current_size_value IS NOT NULL AND NOT EXISTS (
              SELECT 1 FROM block_market_citation citation
              WHERE citation.snapshot_id = snapshot.id AND citation.cited_for = 'CURRENT_SIZE'
          ))
          OR (snapshot.recent_growth IS NOT NULL AND NOT EXISTS (
              SELECT 1 FROM block_market_citation citation
              WHERE citation.snapshot_id = snapshot.id AND citation.cited_for = 'RECENT_GROWTH'
          ))
          OR (snapshot.historical_cagr IS NOT NULL AND NOT EXISTS (
              SELECT 1 FROM block_market_citation citation
              WHERE citation.snapshot_id = snapshot.id AND citation.cited_for = 'HISTORICAL_CAGR'
          ))
          OR (snapshot.forecast_cagr IS NOT NULL AND NOT EXISTS (
              SELECT 1 FROM block_market_citation citation
              WHERE citation.snapshot_id = snapshot.id AND citation.cited_for = 'FORECAST_CAGR'
          ))
      );

    IF violations > 0 THEN
        RAISE EXCEPTION '원시 시장 관측 인용이 누락된 상세 스냅샷 %건이 있다', violations;
    END IF;
END;
$$ LANGUAGE plpgsql;
