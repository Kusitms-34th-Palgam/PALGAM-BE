# PALGAM 통합 ERD 명세

> 작성일: 2026-09-19
>
> 기준: PALGAM-BE Flyway V1–V10
> 목적: 기존 프로토타입 ERD에 인증, 파이프라인 멱등성, 3C 포지셔닝, 좌표 산식 버전, 블록 상세 스냅샷 계약을 합친 최신 데이터 모델

이 문서는 전체 구조를 한눈에 보는 통합본이다. 실제 스키마의 정본은 `src/main/resources/db/migration/`과 `docs/specs/persistence-erd.md`다.

## 전체 관계도

```mermaid
erDiagram
    USERS ||--o{ REFRESH_TOKENS : owns
    USERS ||--o{ BOOKMARK : creates
    USERS ||--o{ COMMENT : writes
    USERS ||--o{ RECENT_BLOCK_VIEW : views
    USERS ||--o{ POSITIONING_MAP : owns

    BLOCK ||--o{ BLOCK_MEGA_TREND : classified_as
    MEGA_TREND ||--o{ BLOCK_MEGA_TREND : groups
    BLOCK ||--o{ BLOCK_ANALYSIS : analyzed_as
    BLOCK_ANALYSIS ||--o{ BLOCK_AXIS_ASSESSMENT : contains
    BLOCK ||--o{ BLOCK_EVIDENCE : supported_by
    CHANNEL ||--o{ BLOCK_EVIDENCE : collected_from

    BLOCK ||--o{ BOOKMARK : bookmarked
    BLOCK ||--o{ COMMENT : discussed
    BLOCK ||--o{ RECENT_BLOCK_VIEW : viewed
    POSITIONING_MAP ||--o{ POSITIONING_MAP_BLOCK : contains
    BLOCK ||--o{ POSITIONING_MAP_BLOCK : placed_as_snapshot

    COMPETITIVE_POSITIONING_RUN ||--o{ COMPETITIVE_OBSERVATION : measures
    COMPETITIVE_COMPANY ||--o{ COMPETITIVE_OBSERVATION : observed_for
    BLOCK ||--o{ COMPETITIVE_OBSERVATION : compared_for
    COMPETITIVE_OBSERVATION ||--o{ COMPETITIVE_OBSERVATION_EVIDENCE : evidenced_by
    COMPETITIVE_POSITIONING_RUN ||--o{ COMPETITIVE_POSITIONING_COORDINATE : produces
    BLOCK ||--o{ COMPETITIVE_POSITIONING_COORDINATE : positioned

    BLOCK ||--o{ BLOCK_DETAIL_SNAPSHOT : has_versions
    BLOCK_DETAIL_SNAPSHOT ||--o{ BLOCK_CUSTOMER_EVIDENCE_AXIS : has_five_axes
    BLOCK_DETAIL_SNAPSHOT ||--o{ BLOCK_CUSTOMER_EVIDENCE : cites
    BLOCK_DETAIL_SNAPSHOT ||--o{ BLOCK_MARKET_SERIES : charts
    BLOCK_DETAIL_SNAPSHOT ||--o{ BLOCK_MARKET_CITATION : supports_market_research

    USERS {
        bigint id PK
        varchar lg_user_id UK
        varchar password_hash
        varchar business_division
    }
    REFRESH_TOKENS {
        bigint id PK
        bigint user_id FK
        varchar token_hash UK
        timestamptz expires_at
    }
    BLOCK {
        bigint id PK
        varchar external_key UK
        varchar title
        varchar business_division
        varchar relation_type
        jsonb keywords
    }
    MEGA_TREND {
        bigint id PK
        varchar code UK
        varchar name UK
        int sort_order
    }
    BLOCK_MEGA_TREND {
        bigint id PK
        bigint block_id FK
        bigint mega_trend_id FK
        smallint display_order
    }
    BLOCK_ANALYSIS {
        bigint id PK
        bigint block_id FK
        int version
        numeric overall_score
        numeric coverage
    }
    BLOCK_AXIS_ASSESSMENT {
        bigint id PK
        bigint block_analysis_id FK
        varchar axis
        smallint score
        varchar status
    }
    BLOCK_EVIDENCE {
        bigint id PK
        bigint block_id FK
        bigint channel_id FK
        text source_url
        varchar source_type
    }
    CHANNEL {
        bigint id PK
        varchar code UK
        varchar name UK
        varchar type
    }
    BOOKMARK {
        bigint id PK
        bigint user_id FK
        bigint block_id FK
    }
    COMMENT {
        bigint id PK
        bigint user_id FK
        bigint block_id FK
        text content
    }
    RECENT_BLOCK_VIEW {
        bigint id PK
        bigint user_id FK
        bigint block_id FK
        timestamptz viewed_at
    }
    POSITIONING_MAP {
        bigint id PK
        bigint user_id FK
        varchar name
        varchar coordinate_formula_version
    }
    POSITIONING_MAP_BLOCK {
        bigint id PK
        bigint positioning_map_id FK
        bigint block_id FK
        numeric relative_x
        numeric relative_y
    }
    WEEKLY_INSIGHT {
        bigint id PK
        varchar business_division
        date week_start
        text content
    }
    COMPETITIVE_POSITIONING_RUN {
        bigint id PK
        varchar run_key UK
        varchar formula_version
        varchar competitor_set_version
        varchar query_version
        jsonb basis
    }
    COMPETITIVE_COMPANY {
        bigint id PK
        varchar company_key UK
        varchar display_name
        boolean is_lg
    }
    COMPETITIVE_OBSERVATION {
        bigint id PK
        bigint run_id FK
        bigint block_id FK
        bigint company_id FK
        varchar metric
        varchar query_tier
        int value
        varchar status
    }
    COMPETITIVE_OBSERVATION_EVIDENCE {
        bigint id PK
        bigint observation_id FK
        varchar evidence_type
        text url
    }
    COMPETITIVE_POSITIONING_COORDINATE {
        bigint id PK
        bigint run_id FK
        bigint block_id FK
        numeric market_activity_x
        numeric lg_deficit_y
        varchar status
    }
    BLOCK_DETAIL_SNAPSHOT {
        bigint id PK
        bigint block_id FK
        int version
        varchar formula_version
        varchar dataset_version
        varchar status
        numeric overall_score
        numeric customer_evidence_score
        numeric market_score
        numeric lg_opportunity_score
        varchar market_scope_type
        varchar market_research_status
    }
    BLOCK_CUSTOMER_EVIDENCE_AXIS {
        bigint id PK
        bigint snapshot_id FK
        smallint display_order
        varchar name
        numeric score
        varchar tone
    }
    BLOCK_CUSTOMER_EVIDENCE {
        bigint id PK
        bigint snapshot_id FK
        int display_order
        varchar title
        date evidence_date
        text url
        varchar source_type
        varchar source_role
        varchar channel
        varchar canonical_key
        varchar duplicate_of_canonical_key
    }
    BLOCK_MARKET_SERIES {
        bigint id PK
        bigint snapshot_id FK
        int display_order
        int series_year
        numeric value
        varchar unit
    }
    BLOCK_MARKET_CITATION {
        bigint id PK
        bigint snapshot_id FK
        int display_order
        varchar cited_for
        text source_url
    }
```

## 테이블 구성과 쓰기 주체

| 영역 | 테이블 | 쓰기 주체 | 핵심 의미 |
|---|---|---|---|
| 인증 | `users`, `refresh_tokens` | Spring | 로그인 사용자와 회전 가능한 refresh token |
| Block 기본 | `block`, `block_analysis`, `block_axis_assessment`, `block_evidence` | Python | 수집 Block, 기존 5축 조사 우선순위, 원문 근거 |
| 분류 | `mega_trend`, `channel` | Flyway | 닫힌 참조 목록 |
| 분류 연결 | `block_mega_trend` | Python | Block당 최대 2개 MegaTrend |
| 사용자 기능 | `bookmark`, `comment`, `recent_block_view` | Spring | 북마크, 댓글, 최근 조회 |
| 저장 맵 | `positioning_map`, `positioning_map_block` | Spring | 사용자가 저장한 상대 좌표 스냅샷 |
| 주간 요약 | `weekly_insight` | Spring | 사업부별 또는 전체 주간 인사이트 |
| 3C 관측 | `competitive_positioning_run`, `competitive_company`, `competitive_observation`, `competitive_observation_evidence` | Python | 실행 단위 비교군 관측과 재현 근거 |
| 3C 좌표 | `competitive_positioning_coordinate` | Python | 시장 활동 X축과 LG 공백 Y축 계산 결과 |
| 블록 상세 | `block_detail_snapshot`, `block_customer_evidence_axis`, `block_customer_evidence`, `block_market_series`, `block_market_citation` | Python | 기존 상세 API가 읽는 버전별 상세 산출물과 시장 인용 |

Spring은 Python 소유 테이블의 점수나 좌표를 다시 계산하지 않는다. 스키마와 참조 데이터는 PALGAM-BE Flyway만 변경한다.

## 블록 상세 스냅샷

`GET /api/blocks/{blockId}`는 별도 v2 경로를 만들지 않고, 해당 Block의 가장 큰 `version`인 `block_detail_snapshot`을 조회한다.

`block_detail_snapshot`에는 `business_type` 컬럼이 없다. 상세 응답의 `businessType`은 `block.business_division`을 그대로 반환하며 허용값은 `LIVING_SOLUTION`, `KITCHEN_SOLUTION`, `BUILTIN_COOKING`, `COMPONENT_SOLUTION`이다.

특히 리빙솔루션 Block의 API 값은 기존과 동일한 `LIVING_SOLUTION`이다. 상세 평가 스냅샷은 포지셔닝 좌표를 소유하지 않는다. 포지셔닝맵의 X/Y는 계속 `competitive_positioning_coordinate.market_activity_x/lg_deficit_y`에서 만든 `relativeX/relativeY`이며, 저장 후에는 `positioning_map_block.relative_x/relative_y` 값을 그대로 사용한다.

### `block_detail_snapshot`

| 필드 묶음 | 컬럼 | 의미 |
|---|---|---|
| 식별·재현 | `block_id`, `version`, `formula_version`, `dataset_version`, `analyzed_at` | 같은 Block의 산출물 버전과 계산·데이터 기준 |
| 상태 | `status`, `status_reason` | `PENDING`/`PARTIAL`/`READY`/`NOT_COMPARABLE` 상태와 사유 |
| 종합 | `overall_score`, `overall_summary` | 상세 화면용 신규 Overall과 요약 |
| E5 | `customer_evidence_score` | 고객 근거 5축 종합 점수 |
| M | `market_score`, `market_size_relative_score`, `recent_growth_relative_score`, `forecast_growth_relative_score` | 시장 규모·최근 성장·전망 성장의 저장 점수 |
| F | `fit_score`, `technology_fit_score`, `customer_channel_fit_score`, `portfolio_fit_score` | LG 적합도와 세부 적합 점수 |
| O | `competition_gap_score`, `lg_opportunity_score` | 경쟁 공백과 LG 기회도 |
| 시장 설명 | `market_name`, `market_scope`, `market_taxonomy`, `market_mapping_*`, `market_scope_type`, `market_research_status*`, `market_geography`, `market_currency`, `market_base_year`, `previous_size_*`, `current_size_*`, `historical_cagr*`, `recent_growth*`, `forecast_cagr*`, `market_source_*` | 시장 카드, 범위 판정, 수집 상태와 원시 관측 |
| 기회 설명 | `judgment`, `business`, `customer_task`, `product_gap`, `competitor_activity` | 최종 판단과 사업·고객·제품·경쟁 맥락 |
| 배열·검증 | `channels`, `related_products`, `related_technologies`, `internal_checks` | 순서 보존 배열과 내부 검증 결과 |

### 상세 하위 테이블

| 테이블 | 행 단위 | 주요 제약 |
|---|---|---|
| `block_customer_evidence_axis` | 스냅샷의 고객 근거 축 1개 | 스냅샷별 이름·표시 순서 유일, 순서 `1..5`, 점수 `0..100` |
| `block_customer_evidence` | 상세 화면 근거 1개 | 표시 순서 유일, `(snapshot_id, md5(url))` 유일 |
| `block_market_series` | 시장 시계열 연도 1개 | 표시 순서와 `(snapshot_id, series_year, unit)` 유일, 값 `>= 0` |
| `block_market_citation` | 시장 조사 인용 1개 | 표시 순서 유일, `(snapshot_id, cited_for, md5(source_url))` 유일 |

`READY` 스냅샷은 고객 근거 축이 정확히 5개여야 한다. 행 개수 규칙은 `assert_block_detail_snapshot_complete()`가 검사하며 Python 적재 트랜잭션이 COMMIT 직전에 호출한다.

## 점수와 결측 의미

- `block_analysis.overall_score`는 기존 5축 조사 우선순위 점수다.
- `block_detail_snapshot.overall_score`는 상세 화면의 `mean(E5, M, O)` 결과다.
- `competitive_positioning_coordinate`는 별도 3C 좌표이며 위 두 점수에 합산하지 않는다.
- 모든 점수에서 `NULL`은 모름 또는 산출 불가이고, 측정된 `0`과 다르다.
- `READY`는 E5, M, F, 경쟁 공백, O, Overall과 상세 입력값이 모두 있어야 한다.
- `NOT_COMPARABLE`은 경쟁 공백·O·Overall을 `NULL`로 두고 `status_reason`과 `internal_checks.competitorComparison`을 남긴다.
- 시장이 있는데 `historical_cagr`를 구하지 못한 경우 `historical_cagr_note`로 이유를 보존한다.
- 시장 범위는 `DIRECT`/`ADJACENT`/`UNRESOLVED`, 조사 완결성은 `COMPLETE`/`PARTIAL`/`FAILED`로 별도 보존한다. V9 행은 소급 판단하지 않아 이 V10 필드가 NULL일 수 있다.
- `historical_cagr`는 동일 범위 실적 기간이 3년 이상일 때만 저장한다. `recent_growth`와 `forecast_cagr`가 모두 있을 때만 BE가 `forecast - recent`(%p)로 UI용 성장 변화와 추이 라벨을 계산한다.

## 멱등성과 핵심 유일성

- `block.external_key`: NULL이 아닌 Python Block의 재실행 식별자다.
- `block_analysis`: `(block_id, version)` 유일.
- `block_detail_snapshot`: `(block_id, version)` 유일.
- `competitive_positioning_run.run_key`: 실행 유일 키.
- `competitive_observation`: `(run_id, block_id, company_id, metric, query_tier)` 유일.
- `competitive_positioning_coordinate`: `(run_id, block_id)` 유일.
- URL은 원문을 보존하고, 긴 `TEXT`에 안전하도록 `md5(url)`은 중복 방지 인덱스에만 사용한다.

## V1–V10 반영 내역

| 버전 | 반영 내용 |
|---|---|
| V1 | 사용자, Block, MegaTrend, 기존 분석·근거, 사용자 기능, 저장 맵, 주간 요약 |
| V2 | 채널 참조 데이터와 파이프라인 멱등 키·중복 방지 |
| V3 | `password_hash`, `refresh_tokens` 인증 저장 |
| V4 | 기존 분석의 `coverage` |
| V5 | 사업부 코드 계약과 `COMPONENT_SOLUTION` 정규화 |
| V6 | 3C 실행·회사·관측·근거·계산 좌표 |
| V7 | `naver_news` 채널 |
| V8 | 저장 맵의 `coordinate_formula_version` |
| V9 | 블록 상세 스냅샷, 고객 근거 5축·근거 목록·시장 시계열 |
| V10 | 시장 taxonomy·범위/수집 판정·이전 규모·결측 사유·복수 시장 인용 |
