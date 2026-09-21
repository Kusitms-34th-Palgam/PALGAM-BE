-- V11 LG opportunity provenance and immutable load contract.
-- V9/V10 rows remain legacy: all V11 parent columns are nullable and are never backfilled.

ALTER TABLE block_detail_snapshot
    ADD COLUMN gap_status VARCHAR(20),
    ADD COLUMN input_bundle_sha256 CHAR(64),
    ADD COLUMN canonical_content_sha256 CHAR(64);

-- Customer evidence classification is decided by AI. Display groups and counts are
-- derived by Spring, so they are deliberately not persisted. Legacy V9/V10 children
-- remain nullable and are never inferred from their URL or title.
ALTER TABLE block_customer_evidence
    ADD COLUMN source_type VARCHAR(30),
    ADD COLUMN source_role VARCHAR(20),
    ADD COLUMN channel VARCHAR(100),
    ADD COLUMN canonical_key VARCHAR(500),
    ADD COLUMN duplicate_of_canonical_key VARCHAR(500),
    ADD CONSTRAINT ck_block_customer_evidence_source_type CHECK (
        source_type IS NULL OR source_type IN (
            'COMMUNITY_POST', 'QA_POST', 'BLOG_POST', 'BLOG_REVIEW',
            'MARKETPLACE_REVIEW', 'VIDEO_REVIEW', 'NEWS_ARTICLE', 'OFFICIAL_PRODUCT',
            'RESEARCH_PAPER', 'CODE_REPOSITORY', 'PATENT', 'MARKET_REPORT'
        )
    ),
    ADD CONSTRAINT ck_block_customer_evidence_source_role CHECK (
        source_role IS NULL OR source_role IN ('DISCOVERY', 'INTERESTED', 'THIRD_PARTY')
    ),
    ADD CONSTRAINT ck_block_customer_evidence_v11_metadata CHECK (
        (source_type IS NULL AND source_role IS NULL AND channel IS NULL
            AND canonical_key IS NULL AND duplicate_of_canonical_key IS NULL)
        OR (source_type IS NOT NULL AND source_role IS NOT NULL
            AND channel IS NOT NULL AND btrim(channel) <> ''
            AND canonical_key IS NOT NULL AND btrim(canonical_key) <> '')
    );
CREATE INDEX idx_block_customer_evidence_snapshot_role_canonical
    ON block_customer_evidence (snapshot_id, source_role, canonical_key);

-- A canonical document cannot belong to two media types in one snapshot. The AI load
-- transaction calls this after inserting all evidence children and before COMMIT.
CREATE FUNCTION assert_block_customer_evidence_classification_complete() RETURNS void AS $$
DECLARE
    violations INT;
BEGIN
    SELECT count(*) INTO violations
    FROM (
        SELECT snapshot_id, canonical_key
        FROM block_customer_evidence
        WHERE canonical_key IS NOT NULL
        GROUP BY snapshot_id, canonical_key
        HAVING count(DISTINCT source_type) <> 1
    ) invalid;
    IF violations > 0 THEN
        RAISE EXCEPTION '같은 canonical_key에 서로 다른 고객 근거 source_type이 지정된 그룹 %건이 있다', violations;
    END IF;
END;
$$ LANGUAGE plpgsql;

ALTER TABLE block_detail_snapshot
    ADD CONSTRAINT ck_block_detail_snapshot_v11_sha256 CHECK (
        (input_bundle_sha256 IS NULL AND canonical_content_sha256 IS NULL)
        OR (
            input_bundle_sha256 ~ '^[0-9a-f]{64}$'
            AND canonical_content_sha256 ~ '^[0-9a-f]{64}$'
        )
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_gap_status CHECK (
        gap_status IS NULL
        OR gap_status IN ('UNKNOWN', 'PROVISIONAL_GAP', 'CONFIRMED')
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_gap_state CHECK (
        gap_status IS NULL
        OR (gap_status = 'UNKNOWN' AND competition_gap_score IS NULL AND lg_opportunity_score IS NULL)
        OR (gap_status = 'PROVISIONAL_GAP' AND competition_gap_score = 100 AND lg_opportunity_score = 100)
        OR (gap_status = 'CONFIRMED' AND competition_gap_score = 0 AND lg_opportunity_score BETWEEN 0 AND 100)
    );

-- V9 required the retired F score and its three inputs for READY/O.  Preserve that
-- contract for legacy rows, while V11 stores public O directly from reviewed evidence.
ALTER TABLE block_detail_snapshot
    DROP CONSTRAINT ck_block_detail_snapshot_ready,
    DROP CONSTRAINT ck_block_detail_snapshot_opportunity_inputs,
    ADD CONSTRAINT ck_block_detail_snapshot_ready CHECK (
        status <> 'READY'
        OR (
            gap_status IS NULL
            AND customer_evidence_score IS NOT NULL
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
        OR (
            gap_status IS NOT NULL
            AND customer_evidence_score IS NOT NULL
            AND market_score IS NOT NULL
            AND lg_opportunity_score IS NOT NULL
            AND overall_score IS NOT NULL
        )
    ),
    ADD CONSTRAINT ck_block_detail_snapshot_opportunity_inputs CHECK (
        gap_status IS NOT NULL
        OR input_bundle_sha256 IS NOT NULL
        OR (fit_score IS NOT NULL AND competition_gap_score IS NOT NULL)
        OR lg_opportunity_score IS NULL
    );

CREATE UNIQUE INDEX uq_block_detail_snapshot_block_input_bundle
    ON block_detail_snapshot (block_id, input_bundle_sha256)
    WHERE input_bundle_sha256 IS NOT NULL;

CREATE TABLE block_lg_opportunity_observation (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    observation_id VARCHAR(200) NOT NULL,
    capability_taxonomy VARCHAR(200) NOT NULL,
    company VARCHAR(200) NOT NULL,
    subject_kind VARCHAR(20) NOT NULL,
    name VARCHAR(500) NOT NULL,
    observation_status VARCHAR(20) NOT NULL,
    capability_match BOOLEAN,
    url TEXT NOT NULL,
    retrieved_at TIMESTAMPTZ NOT NULL,
    document_sha256 VARCHAR(64),
    review_version VARCHAR(100) NOT NULL,
    quote TEXT,
    source_role VARCHAR(20) NOT NULL,
    competitor_slot SMALLINT,
    CONSTRAINT pk_block_lg_opportunity_observation PRIMARY KEY (id),
    CONSTRAINT fk_block_lg_opportunity_observation_snapshot
        FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_lg_opportunity_observation_snapshot_observation
        UNIQUE (snapshot_id, observation_id),
    CONSTRAINT ck_block_lg_opportunity_observation_kind
        CHECK (subject_kind IN ('PRODUCT', 'TECHNOLOGY')),
    CONSTRAINT ck_block_lg_opportunity_observation_status
        CHECK (observation_status IN ('CONFIRMED', 'UNKNOWN')),
    CONSTRAINT ck_block_lg_opportunity_observation_review
        CHECK (
            (observation_status = 'CONFIRMED'
                AND capability_match IS NOT NULL
                AND document_sha256 ~ '^[0-9a-f]{64}$'
                AND quote IS NOT NULL AND btrim(quote) <> '')
            OR (observation_status = 'UNKNOWN' AND capability_match IS NULL)
        ),
    CONSTRAINT ck_block_lg_opportunity_observation_document_sha256
        CHECK (document_sha256 IS NULL OR document_sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_block_lg_opportunity_observation_source_role
        CHECK (
            (source_role = 'LG' AND competitor_slot IS NULL)
            OR (source_role = 'COMPETITOR' AND competitor_slot BETWEEN 1 AND 4)
        )
);
CREATE UNIQUE INDEX uq_block_lg_opportunity_observation_competitor_slot
    ON block_lg_opportunity_observation (snapshot_id, competitor_slot)
    WHERE source_role = 'COMPETITOR';
CREATE INDEX idx_block_lg_opportunity_observation_snapshot_kind
    ON block_lg_opportunity_observation (snapshot_id, subject_kind, name, id);

CREATE TABLE block_lg_opportunity_internal_check (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    snapshot_id BIGINT NOT NULL,
    check_type VARCHAR(100) NOT NULL,
    check_status VARCHAR(30) NOT NULL,
    note TEXT,
    CONSTRAINT pk_block_lg_opportunity_internal_check PRIMARY KEY (id),
    CONSTRAINT fk_block_lg_opportunity_internal_check_snapshot
        FOREIGN KEY (snapshot_id) REFERENCES block_detail_snapshot (id),
    CONSTRAINT uq_block_lg_opportunity_internal_check_snapshot_type UNIQUE (snapshot_id, check_type)
);
CREATE INDEX idx_block_lg_opportunity_internal_check_snapshot
    ON block_lg_opportunity_internal_check (snapshot_id, check_type);

-- Call before COMMIT after all V11 children have been inserted. PROVISIONAL_GAP and
-- CONFIRMED require at least one completed LG observation and one completed observation
-- in each fixed competitor slot. The parent CHECK deliberately remains row-local.
-- Call before COMMIT after all V11 children have been inserted. This validates the
-- parent gap/O truth table against reviewed child verdicts, not merely child presence.
CREATE FUNCTION assert_block_lg_opportunity_provenance_complete() RETURNS void AS $$
DECLARE
    violations INT;
BEGIN
    SELECT count(*) INTO violations
    FROM block_detail_snapshot snapshot
    WHERE snapshot.gap_status IN ('PROVISIONAL_GAP', 'CONFIRMED')
      AND (
          EXISTS (
              SELECT 1 FROM block_lg_opportunity_observation observation
              WHERE observation.snapshot_id = snapshot.id
                AND observation.source_role = 'LG'
                AND observation.observation_status <> 'CONFIRMED'
          )
          OR NOT EXISTS (
              SELECT 1 FROM block_lg_opportunity_observation observation
              WHERE observation.snapshot_id = snapshot.id
                AND observation.source_role = 'LG'
                AND observation.observation_status = 'CONFIRMED'
          )
          OR (SELECT count(*) FROM block_lg_opportunity_observation observation
              WHERE observation.snapshot_id = snapshot.id
                AND observation.source_role = 'COMPETITOR'
                AND observation.observation_status = 'CONFIRMED') <> 4
          OR (
              snapshot.gap_status = 'PROVISIONAL_GAP'
              AND (
                  EXISTS (SELECT 1 FROM block_lg_opportunity_observation observation
                          WHERE observation.snapshot_id = snapshot.id AND observation.source_role = 'LG'
                            AND observation.capability_match IS DISTINCT FROM false)
                  OR EXISTS (SELECT 1 FROM block_lg_opportunity_observation observation
                             WHERE observation.snapshot_id = snapshot.id AND observation.source_role = 'COMPETITOR'
                               AND observation.capability_match IS DISTINCT FROM true)
              )
          )
          OR (
              snapshot.gap_status = 'CONFIRMED'
              AND snapshot.lg_opportunity_score <> CASE
                  WHEN EXISTS (SELECT 1 FROM block_lg_opportunity_observation observation
                               WHERE observation.snapshot_id = snapshot.id AND observation.source_role = 'LG'
                                 AND observation.capability_match = true) THEN 0
                  ELSE (SELECT count(*) * 25 FROM block_lg_opportunity_observation observation
                        WHERE observation.snapshot_id = snapshot.id AND observation.source_role = 'COMPETITOR'
                          AND observation.capability_match = true)
              END
          )
      );
    IF violations > 0 THEN
        RAISE EXCEPTION 'LG 및 경쟁사 4건 근거가 완결되지 않은 V11 기회 스냅샷 %건이 있다', violations;
    END IF;
END;
$$ LANGUAGE plpgsql;

-- Generated SQL calls this function before attempting an INSERT. A returned id is an
-- exact replay; NULL reserves no row and permits a new append. The advisory lock makes
-- the identity check/insert sequence serial per block. A collision raises before mutation.
CREATE FUNCTION verify_block_detail_snapshot_input_bundle(
    p_block_id BIGINT,
    p_input_bundle_sha256 CHAR(64),
    p_canonical_content_sha256 CHAR(64)
) RETURNS BIGINT AS $$
DECLARE
    existing_id BIGINT;
    existing_content CHAR(64);
BEGIN
    PERFORM pg_advisory_xact_lock(p_block_id);
    SELECT id, canonical_content_sha256 INTO existing_id, existing_content
    FROM block_detail_snapshot
    WHERE block_id = p_block_id AND input_bundle_sha256 = p_input_bundle_sha256;
    IF existing_id IS NULL THEN
        RETURN NULL;
    END IF;
    IF existing_content <> p_canonical_content_sha256 THEN
        RAISE EXCEPTION 'input_bundle_sha256 identity collision for block %', p_block_id;
    END IF;
    RETURN existing_id;
END;
$$ LANGUAGE plpgsql;

CREATE FUNCTION reject_block_detail_snapshot_v11_mutation() RETURNS trigger AS $$
BEGIN
    IF OLD.input_bundle_sha256 IS NOT NULL THEN
        RAISE EXCEPTION 'V11 block detail snapshots are immutable';
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER trg_block_detail_snapshot_v11_immutable
    BEFORE UPDATE ON block_detail_snapshot
    FOR EACH ROW EXECUTE FUNCTION reject_block_detail_snapshot_v11_mutation();
