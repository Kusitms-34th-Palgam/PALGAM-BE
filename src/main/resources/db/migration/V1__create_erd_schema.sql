-- PALGAM shared PostgreSQL schema.
-- IDs are database-issued, while timestamps are supplied by the writing application.

CREATE TABLE users (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    lg_user_id VARCHAR(100) NOT NULL,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(255),
    business_division VARCHAR(30),
    last_visited_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_lg_user_id UNIQUE (lg_user_id),
    CONSTRAINT uq_users_email UNIQUE (email)
);

CREATE TABLE block (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    title VARCHAR(200) NOT NULL,
    summary TEXT,
    business_division VARCHAR(30) NOT NULL,
    relation_type VARCHAR(20),
    keywords JSONB NOT NULL DEFAULT '[]'::jsonb,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_block PRIMARY KEY (id),
    CONSTRAINT ck_block_relation_type CHECK (
        relation_type IS NULL
        OR relation_type IN ('FUTURE', 'INNOVATION', 'STABLE', 'EXPANSION')
    )
);

CREATE TABLE channel (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(20) NOT NULL,
    CONSTRAINT pk_channel PRIMARY KEY (id),
    CONSTRAINT uq_channel_code UNIQUE (code),
    CONSTRAINT uq_channel_name UNIQUE (name),
    CONSTRAINT ck_channel_type CHECK (
        type IN (
            'SOCIAL', 'COMMUNITY', 'CROWDFUNDING', 'COMMERCE',
            'NEWS', 'AWARD', 'EXHIBITION', 'SEARCH'
        )
    )
);

CREATE TABLE mega_trend (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    code VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    sort_order INT NOT NULL DEFAULT 0,
    CONSTRAINT pk_mega_trend PRIMARY KEY (id),
    CONSTRAINT uq_mega_trend_code UNIQUE (code),
    CONSTRAINT uq_mega_trend_name UNIQUE (name)
);

CREATE TABLE block_analysis (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    block_id BIGINT NOT NULL,
    version INT NOT NULL,
    overall_score NUMERIC(5, 2),
    lg_connection JSONB,
    why_trending JSONB NOT NULL DEFAULT '[]'::jsonb,
    competitor_startup JSONB NOT NULL DEFAULT '[]'::jsonb,
    analyzed_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_block_analysis PRIMARY KEY (id),
    CONSTRAINT fk_block_analysis_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT uq_block_analysis_block_version UNIQUE (block_id, version),
    CONSTRAINT ck_block_analysis_version CHECK (version >= 1),
    CONSTRAINT ck_block_analysis_overall_score CHECK (
        overall_score IS NULL OR (overall_score >= 0 AND overall_score <= 100)
    )
);

CREATE TABLE block_axis_assessment (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    block_analysis_id BIGINT NOT NULL,
    axis VARCHAR(20) NOT NULL,
    score SMALLINT,
    status VARCHAR(20) NOT NULL,
    rationale TEXT,
    CONSTRAINT pk_block_axis_assessment PRIMARY KEY (id),
    CONSTRAINT fk_block_axis_assessment_analysis
        FOREIGN KEY (block_analysis_id) REFERENCES block_analysis (id),
    CONSTRAINT uq_block_axis_assessment_analysis_axis
        UNIQUE (block_analysis_id, axis),
    CONSTRAINT ck_block_axis_assessment_axis CHECK (
        axis IN ('PAIN', 'ATTENTION', 'PRODUCT', 'TECHNOLOGY', 'COMMITMENT')
    ),
    CONSTRAINT ck_block_axis_assessment_score CHECK (
        score IS NULL OR (score >= 1 AND score <= 4)
    ),
    CONSTRAINT ck_block_axis_assessment_status CHECK (
        status IN ('UNASSESSED', 'INSUFFICIENT', 'SUPPORTED', 'MIXED', 'COUNTER_ONLY')
    )
);

CREATE TABLE block_evidence (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    block_id BIGINT NOT NULL,
    channel_id BIGINT NOT NULL,
    source_title VARCHAR(500),
    source_url TEXT NOT NULL,
    source_type VARCHAR(20) NOT NULL,
    content TEXT,
    published_at TIMESTAMPTZ,
    collected_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_block_evidence PRIMARY KEY (id),
    CONSTRAINT fk_block_evidence_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT fk_block_evidence_channel FOREIGN KEY (channel_id) REFERENCES channel (id),
    CONSTRAINT ck_block_evidence_source_type CHECK (
        source_type IN ('ORIGINAL', 'SEARCH_RESULT')
    )
);

CREATE TABLE block_mega_trend (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    block_id BIGINT NOT NULL,
    mega_trend_id BIGINT NOT NULL,
    display_order SMALLINT NOT NULL DEFAULT 1,
    CONSTRAINT pk_block_mega_trend PRIMARY KEY (id),
    CONSTRAINT fk_block_mega_trend_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT fk_block_mega_trend_mega_trend
        FOREIGN KEY (mega_trend_id) REFERENCES mega_trend (id),
    CONSTRAINT uq_block_mega_trend_block_mega_trend
        UNIQUE (block_id, mega_trend_id),
    CONSTRAINT uq_block_mega_trend_block_display_order
        UNIQUE (block_id, display_order),
    CONSTRAINT ck_block_mega_trend_display_order CHECK (display_order IN (1, 2))
);

CREATE TABLE bookmark (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    block_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_bookmark PRIMARY KEY (id),
    CONSTRAINT fk_bookmark_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_bookmark_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT uq_bookmark_user_block UNIQUE (user_id, block_id)
);

CREATE TABLE comment (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    block_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_comment PRIMARY KEY (id),
    CONSTRAINT fk_comment_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT fk_comment_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE recent_block_view (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    block_id BIGINT NOT NULL,
    viewed_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_recent_block_view PRIMARY KEY (id),
    CONSTRAINT fk_recent_block_view_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_recent_block_view_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT uq_recent_block_view_user_block UNIQUE (user_id, block_id)
);

CREATE TABLE positioning_map (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    user_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_positioning_map PRIMARY KEY (id),
    CONSTRAINT fk_positioning_map_user FOREIGN KEY (user_id) REFERENCES users (id)
);

CREATE TABLE positioning_map_block (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    positioning_map_id BIGINT NOT NULL,
    block_id BIGINT NOT NULL,
    relative_x NUMERIC(7, 6) NOT NULL,
    relative_y NUMERIC(7, 6) NOT NULL,
    display_order INT NOT NULL DEFAULT 0,
    CONSTRAINT pk_positioning_map_block PRIMARY KEY (id),
    CONSTRAINT fk_positioning_map_block_map
        FOREIGN KEY (positioning_map_id) REFERENCES positioning_map (id),
    CONSTRAINT fk_positioning_map_block_block FOREIGN KEY (block_id) REFERENCES block (id),
    CONSTRAINT uq_positioning_map_block_map_block
        UNIQUE (positioning_map_id, block_id),
    CONSTRAINT ck_positioning_map_block_relative_x CHECK (relative_x >= 0 AND relative_x <= 1),
    CONSTRAINT ck_positioning_map_block_relative_y CHECK (relative_y >= 0 AND relative_y <= 1)
);

CREATE TABLE weekly_insight (
    id BIGINT GENERATED ALWAYS AS IDENTITY,
    business_division VARCHAR(30),
    week_start DATE NOT NULL,
    content TEXT NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_weekly_insight PRIMARY KEY (id),
    CONSTRAINT ck_weekly_insight_week_start_monday CHECK (
        EXTRACT(ISODOW FROM week_start) = 1
    )
);

-- Foreign-key lookup indexes used by collection, home, and user views.
CREATE INDEX idx_block_analysis_block_id ON block_analysis (block_id);
CREATE INDEX idx_block_axis_assessment_analysis_id
    ON block_axis_assessment (block_analysis_id);
CREATE INDEX idx_block_evidence_block_id ON block_evidence (block_id);
CREATE INDEX idx_block_evidence_channel_id ON block_evidence (channel_id);
CREATE INDEX idx_block_mega_trend_mega_trend_id ON block_mega_trend (mega_trend_id);
CREATE INDEX idx_bookmark_block_id ON bookmark (block_id);
CREATE INDEX idx_comment_block_id ON comment (block_id);
CREATE INDEX idx_recent_block_view_block_id ON recent_block_view (block_id);
CREATE INDEX idx_recent_block_view_user_viewed_at
    ON recent_block_view (user_id, viewed_at DESC);
CREATE INDEX idx_positioning_map_user_id ON positioning_map (user_id);
CREATE INDEX idx_positioning_map_block_map_id
    ON positioning_map_block (positioning_map_id);
CREATE INDEX idx_positioning_map_block_block_id ON positioning_map_block (block_id);

-- NULL business_division represents the single all-business-divisions insight.
CREATE UNIQUE INDEX uq_weekly_insight_business_week
    ON weekly_insight (business_division, week_start)
    WHERE business_division IS NOT NULL;
CREATE UNIQUE INDEX uq_weekly_insight_all_business_week
    ON weekly_insight (week_start)
    WHERE business_division IS NULL;

-- MegaTrend is a closed, application-independent list shared with Python.
INSERT INTO mega_trend (code, name, sort_order) VALUES
    ('SINGLE_PERSON', '1인 가구', 0),
    ('PET', '펫', 1),
    ('WELLNESS', '건강·웰니스', 2),
    ('AGING', '시니어·에이징', 3),
    ('SMALL_SPACE', '소형 주거·공간 효율', 4),
    ('SUSTAINABILITY', '친환경·지속가능성', 5),
    ('SMART_HOME', '스마트홈·자동화', 6),
    ('PREMIUM_CARE', '프리미엄 케어', 7);
