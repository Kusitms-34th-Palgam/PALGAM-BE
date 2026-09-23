# ERD 기반 영속 모델

> 공유 PostgreSQL의 데이터 의미와 저장 계약을 정의하는 기능 수준 Source of Truth다.
> 테이블·컬럼·제약·쓰기 주체·초기 참조 데이터가 바뀌면 구현 변경과 같은 PR에서 이 문서를 갱신한다.

## 개요

Python이 수집·분석한 `Block` 데이터를 Flyway가 관리하는 공유 PostgreSQL에 저장하고, Spring이 이를 조회해 트렌드 맵·상세·홈·사용자 기능을 제공한다. `MegaTrend`는 `Block`을 분류하는 닫힌 참조 목록이며 별도의 `Theme` 엔티티는 두지 않는다.

스키마 변경의 소유자는 PALGAM-BE Flyway다. Python과 Spring은 아래 테이블·컬럼·문자열 값·시간대 계약을 함께 사용한다. 모든 PK는 `BIGINT`이며 DB identity가 발급한다. 신규 행 INSERT 시 Python과 Spring 모두 `id`를 직접 지정하지 않는다.

전체 테이블 관계와 V1–V10 변경 내역은 [`PALGAM 통합 ERD 명세`](../erd/palgam-integrated-erd.md)에서 함께 확인한다.

## 동작

### 관계와 조회 의미

- `Block`은 `BlockMegaTrend`를 통해 0~2개의 `MegaTrend`에 연결된다. 연결이 없는 Block은 `unclassifiedBlockCount`로 별도 집계한다.
- 홈 히트맵의 행은 `MegaTrend`, 열은 `Channel`이다. 각 셀은 해당 MegaTrend에 연결되고 최신 `block_detail_snapshot`의 `BlockCustomerEvidence`가 해당 Channel에 하나 이상 있는 **distinct Block 수**다. 여러 MegaTrend에 연결된 Block은 각 행에서 각각 한 번씩 센다.
- 메가 트렌드 트리맵은 별도 좌표 엔티티를 추가하지 않는다. Spring이 `BlockMegaTrend → Block → 최신 BlockDetailSnapshot`을 조회하고 프런트가 `overallScore`로 타일 크기를 계산한다. 점수가 `NULL`이면 `PENDING`/`UNIFORM`으로 처리한다.
- `block_analysis`, `block_axis_assessment`, `block_evidence`는 V12 마이그레이션으로 완전히 삭제(DROP)되었다. 블록 목록·상세·북마크·최근 본 화면·포지셔닝 맵·대시보드가 사용자에게 표시하는 Overall과 근거는 Block별 최대 `version` `block_detail_snapshot` 및 `block_customer_evidence`를 쓴다.

### Python AI 분류 저장 흐름

Python은 고정된 `MegaTrend.code` 목록을 AI 입력에 포함하고, 최대 2개의 코드와 검토용 `reason`을 받는다. 반환 코드가 실제 `MegaTrend`에 존재하는지 확인한 뒤 `BlockMegaTrend`를 저장하거나 교체한다. `reason`은 로그·검토용이며 DB에는 저장하지 않는다. 근거가 약하면 빈 배열을 저장한다.

## 스키마 계약

모든 FK는 참조 대상의 `id`를 가리키며, 도메인 엔티티 간 무분별한 양방향 컬렉션·cascade·orphan removal은 사용하지 않는다. 아래 표에서 `NULL`은 값 없음 또는 근거 부족을 의미하며, 별도 표기가 없으면 `NOT NULL`이다.

### 사용자·콘텐츠·분류

| 테이블 | 컬럼 | 타입·제약·의미 |
|---|---|---|
| `users` | `id` | `BIGINT` PK, DB identity |
|  | `lg_user_id` | `VARCHAR(100)` UNIQUE, 로그인 식별자 |
|  | `name` | `VARCHAR(100)`, 표시 이름 |
|  | `email` | `VARCHAR(255)` UNIQUE NULL |
|  | `business_division` | `VARCHAR(30)` NULL, BusinessDivision 계약 |
|  | `password_hash` | `VARCHAR(100)`, 단방향 비밀번호 해시 |
|  | `last_visited_at` | `TIMESTAMPTZ` NULL |
|  | `created_at`, `updated_at` | `TIMESTAMPTZ` |
| `refresh_tokens` | `id` | `BIGINT` PK, DB identity |
|  | `user_id` | `BIGINT` FK → `users.id` |
|  | `token_hash` | `VARCHAR(255)` UNIQUE, 원문 토큰을 저장하지 않음 |
|  | `expires_at` | `TIMESTAMPTZ`, 만료 시각 |
|  | `revoked_at` | `TIMESTAMPTZ` NULL, 폐기 시각 |
|  | `created_at`, `updated_at` | `TIMESTAMPTZ` |
| `block` | `id` | `BIGINT` PK, DB identity |
|  | `title` | `VARCHAR(200)`, 카드 제목 |
|  | `summary` | `TEXT` NULL |
|  | `business_division` | `VARCHAR(30)`, BusinessDivision 계약 |
|  | `relation_type` | `VARCHAR(20)` NULL, `FUTURE`/`INNOVATION`/`STABLE`/`EXPANSION`. Python 파이프라인 소유이며 Spring 응답 계약에서는 사용하지 않는다 |
|  | `keywords` | `JSONB`, 문자열 배열, 기본값 `[]` |
|  | `external_key` | `VARCHAR(200)` NULL, Python 파이프라인의 재실행 식별자. Spring이 만든 행은 NULL |
|  | `created_at`, `updated_at` | `TIMESTAMPTZ` |
| `mega_trend` | `id` | `BIGINT` PK, DB identity |
|  | `code` | `VARCHAR(50)` UNIQUE, 안정적인 코드 |
|  | `name` | `VARCHAR(100)` UNIQUE, 화면 표시 이름 |
|  | `description` | `TEXT` NULL, 분류 기준 설명 |
|  | `sort_order` | `INT`, 기본값 `0` |
| `block_mega_trend` | `id` | `BIGINT` PK, DB identity |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `mega_trend_id` | `BIGINT` FK → `mega_trend.id` |
|  | `display_order` | `SMALLINT`, 기본값 `1`, `1..2` CHECK |
| `block_analysis` | `id` | `BIGINT` PK, DB identity |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `version` | `INT`, `>= 1` CHECK |
|  | `overall_score` | `NUMERIC(5,2)` NULL, `0..100` CHECK. 측정된 축만으로 계산한 조사 우선순위 부분 점수일 수 있다. `0.00`은 측정값이고 `NULL`만 미산출. 사용자 표시 Overall의 원천이 아니며 그 값은 최신 `block_detail_snapshot.overall_score`다 |
|  | `coverage` | `NUMERIC(3,2)` NULL, `0..1` CHECK. 조사 우선순위 점수 계산에 포함된 축 가중치의 합. `NULL`은 계산 근거 미상. 목록 응답의 호환 필드 `coverage` 원천이 아니다 |
|  | `lg_connection` | `JSONB` NULL, LG 연관성 설명 |
|  | `why_trending` | `JSONB`, `{text, sourceUrl}` 배열, 기본값 `[]` |
|  | `competitor_startup` | `JSONB`, 경쟁사 사례 배열, 기본값 `[]` |
|  | `analyzed_at` | `TIMESTAMPTZ`, 분석 확정 시각 |
| `block_axis_assessment` | `id` | `BIGINT` PK, DB identity |
|  | `block_analysis_id` | `BIGINT` FK → `block_analysis.id` |
|  | `axis` | `VARCHAR(20)`, `PAIN`/`ATTENTION`/`PRODUCT`/`TECHNOLOGY`/`COMMITMENT` |
|  | `score` | `SMALLINT` NULL, `1..4` CHECK |
|  | `status` | `VARCHAR(20)`, `UNASSESSED`/`INSUFFICIENT`/`SUPPORTED`/`MIXED`/`COUNTER_ONLY` |
|  | `rationale` | `TEXT` NULL, 판단 또는 보류 이유 |
| `block_evidence` | `id` | `BIGINT` PK, DB identity |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `channel_id` | `BIGINT` FK → `channel.id` |
|  | `source_title` | `VARCHAR(500)` NULL |
|  | `source_url` | `TEXT`, 실제 자료 URL |
|  | `source_type` | `VARCHAR(20)`, `ORIGINAL`/`SEARCH_RESULT` |
|  | `content` | `TEXT` NULL, 본문·발췌 |
|  | `published_at` | `TIMESTAMPTZ` NULL |
|  | `collected_at` | `TIMESTAMPTZ`, 수집 시각 |
| `channel` | `id` | `BIGINT` PK, DB identity |
|  | `code` | `VARCHAR(50)` UNIQUE, Python 공유 코드 |
|  | `name` | `VARCHAR(100)` UNIQUE |
|  | `type` | `VARCHAR(20)`, `SOCIAL`/`COMMUNITY`/`CROWDFUNDING`/`COMMERCE`/`NEWS`/`AWARD`/`EXHIBITION`/`SEARCH` |

### 사용자 기능·주간 요약

| 테이블 | 컬럼 | 타입·제약·의미 |
|---|---|---|
| `bookmark` | `id` | `BIGINT` PK, DB identity |
|  | `user_id` | `BIGINT` FK → `users.id` |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `created_at` | `TIMESTAMPTZ` |
| `comment` | `id` | `BIGINT` PK, DB identity |
|  | `user_id` | `BIGINT` FK → `users.id` |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `content` | `TEXT` |
|  | `created_at`, `updated_at` | `TIMESTAMPTZ` |
| `recent_block_view` | `id` | `BIGINT` PK, DB identity |
|  | `user_id` | `BIGINT` FK → `users.id` |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `viewed_at` | `TIMESTAMPTZ` |
| `positioning_map` | `id` | `BIGINT` PK, DB identity |
|  | `user_id` | `BIGINT` FK → `users.id` |
|  | `name` | `VARCHAR(100)` |
|  | `coordinate_formula_version` | `VARCHAR(100)` NULL, 저장 당시 좌표 산식 버전. NULL은 버전을 알 수 없는 과거 맵 |
|  | `created_at`, `updated_at` | `TIMESTAMPTZ` |
| `positioning_map_block` | `id` | `BIGINT` PK, DB identity |
|  | `positioning_map_id` | `BIGINT` FK → `positioning_map.id` |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `relative_x`, `relative_y` | `NUMERIC(7,6)`, `0..1` CHECK |
|  | `display_order` | `INT`, 기본값 `0` |
| `weekly_insight` | `id` | `BIGINT` PK, DB identity |
|  | `business_division` | `VARCHAR(30)` NULL, NULL은 전체 사업부 |
|  | `week_start` | `DATE`, 해당 주 월요일 |
|  | `content` | `TEXT` |
|  | `updated_at` | `TIMESTAMPTZ` |

### 3C 경쟁 포지셔닝

산식·상태 어휘·필드 의미의 정본은 PALGAM-AI `docs/specs/competitive-positioning.md`다. 이 저장소는 DDL과 조회만 소유하며 산식을 재정의하지 않는다.

`positioning_map` / `positioning_map_block`은 사용자가 고른 Block의 저장 좌표이고, 아래 테이블은 파이프라인이 계산한 3C 결과다. 책임이 다르므로 섞지 않고 `competitive_` 접두사로 분리한다. 좌표는 `block_analysis.overall_score`나 5축 점수에 합산하지 않으며, 두 축을 곱한 단일 순위 점수도 만들지 않는다.

| 테이블 | 컬럼 | 타입·제약·의미 |
|---|---|---|
| `competitive_positioning_run` | `id` | `BIGINT` PK, DB identity |
|  | `run_key` | `VARCHAR(100)` UNIQUE, 실행 식별자. 재적재 시 같은 실행임을 판별한다 |
|  | `formula_version` | `VARCHAR(100)`, 산식 버전. 질의·비교군·상한·귀속 기준을 포함한다 |
|  | `competitor_set_version` | `VARCHAR(100)`, 사용한 비교군 설정 버전 |
|  | `query_version` | `VARCHAR(100)`, 사용한 질의 버전 |
|  | `news_attribution` | `VARCHAR(10)`, `STRICT`/`TOKEN`/`LOOSE` |
|  | `basis` | `JSONB`, 실제로 측정한 지표 코드 배열. `PATENT`/`PRODUCT`/`NEWS`만 허용하며 빈 배열을 허용하지 않는다 |
|  | `basis_weight` | `NUMERIC(3,2)`, `0 초과 1 이하` CHECK. 계산에 들어간 지표 가중치의 합 |
|  | `scale_patent`, `scale_news` | `NUMERIC(12,4)` NULL, 실제 사용한 정규화 상한. 측정하지 않은 지표는 NULL |
|  | `minimum_market_activity` | `NUMERIC(5,2)`, `0..100` CHECK. `LOW_ACTIVITY` 임계값 |
|  | `generated_at` | `TIMESTAMPTZ`, 좌표 산출 시각 |
|  | `created_at` | `TIMESTAMPTZ`, 적재 시각 |
| `competitive_company` | `id` | `BIGINT` PK, DB identity |
|  | `company_key` | `VARCHAR(100)` UNIQUE, 설정과 관측이 공유하는 안정 키. 표시명이 아니다 |
|  | `display_name` | `VARCHAR(100)`, 표시명 |
|  | `is_lg` | `BOOLEAN`, 한 Block의 비교군에 정확히 1개 |
|  | `news_aliases`, `patent_aliases` | `JSONB`, 문자열 배열, 기본값 `[]`. 뉴스 별칭과 특허 출원인 별칭은 같지 않다 |
|  | `created_at`, `updated_at` | `TIMESTAMPTZ` |
| `competitive_observation` | `id` | `BIGINT` PK, DB identity |
|  | `run_id` | `BIGINT` FK → `competitive_positioning_run.id` |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `company_id` | `BIGINT` FK → `competitive_company.id` |
|  | `metric` | `VARCHAR(10)`, `PATENT`/`PRODUCT`/`NEWS` |
|  | `query_tier` | `VARCHAR(10)`, `CATEGORY`/`FEATURE`. 뉴스만 두 계층을 가지며 그 외 지표는 `CATEGORY` |
|  | `value` | `INTEGER` NULL, 중복 제거 후 관측값. 비수집 상태면 NULL이며 0이 아니다 |
|  | `status` | `VARCHAR(20)`, `COLLECTED`/`EMPTY`/`PARTIAL`/`NOT_CONFIGURED`/`AUTH_REQUIRED`/`RATE_LIMITED`/`ACCESS_BLOCKED`/`FAILED`/`ALIAS_UNVERIFIED` |
|  | `window_start`, `window_end` | `TIMESTAMPTZ` NULL, 관측 기간. 수집에 성공한 관측은 필수 |
|  | `query_string` | `TEXT`, 실제 사용한 질의 문자열 전체 |
|  | `collected_at` | `TIMESTAMPTZ`, 수집 시각. 게시 시각과 다르다 |
|  | `dedup_method` | `VARCHAR(50)` NULL, 중복 제거 기준. 수집에 성공한 관측은 필수 |
|  | `row_count_raw` | `INTEGER` NULL, 중복 제거 전 행 수 |
| `competitive_observation_evidence` | `id` | `BIGINT` PK, DB identity |
|  | `observation_id` | `BIGINT` FK → `competitive_observation.id` |
|  | `evidence_type` | `VARCHAR(20)`, `OFFICIAL_PRODUCT`/`NEWS_ARTICLE`/`PATENT_SEARCH` |
|  | `url` | `TEXT`, 출처 URL |
|  | `captured_at` | `TIMESTAMPTZ`, 확보 시각 |
|  | `note` | `TEXT` NULL, 판단 근거 요약. 원문 전문을 넣지 않는다 |
| `competitive_positioning_coordinate` | `id` | `BIGINT` PK, DB identity |
|  | `run_id` | `BIGINT` FK → `competitive_positioning_run.id` |
|  | `block_id` | `BIGINT` FK → `block.id` |
|  | `patent_activity`, `product_activity`, `news_activity` | `NUMERIC(5,2)` NULL, `0..100` CHECK |
|  | `patent_gap`, `product_gap`, `news_gap` | `NUMERIC(5,4)` NULL, `0..1` CHECK |
|  | `market_activity_x` | `NUMERIC(5,2)` NULL, X축. 계산 불가면 NULL |
|  | `lg_deficit_y` | `NUMERIC(5,2)` NULL, Y축. 계산 불가이거나 표시하지 않는 판정이면 NULL |
|  | `status` | `VARCHAR(20)`, `READY`/`READY_PARTIAL_BASIS`/`PARTIAL`/`LOW_ACTIVITY`/`OUT_OF_SCOPE`/`NOT_COMPARABLE` |
|  | `reason` | `TEXT` NULL, `READY`가 아닐 때의 사유 |
|  | `scope_rationale` | `TEXT` NULL, 사업 영역 판정 근거 |

### 복합 제약·인덱스

- `block_mega_trend`: `UNIQUE(block_id, mega_trend_id)`, `UNIQUE(block_id, display_order)`. Block당 최대 2개라는 상한은 Python 저장 로직에서도 검증한다.
- `block`: `external_key IS NOT NULL`인 행만 대상으로 하는 partial unique index를 둔다. Python은 이 키로 Block을 식별해 재실행 시 중복 INSERT를 DB가 거부하게 한다.
- `block_evidence`: `(block_id, source_type, md5(source_url))` 표현식 unique index를 둔다. `source_url`이 `TEXT`라 btree 엔트리 상한을 넘길 수 있어 원문 값 대신 digest를 인덱싱한다.
- `block_analysis`: `UNIQUE(block_id, version)`.
- `block_axis_assessment`: `UNIQUE(block_analysis_id, axis)`.
- `bookmark`: `UNIQUE(user_id, block_id)`.
- `recent_block_view`: `UNIQUE(user_id, block_id)` 및 `(user_id, viewed_at DESC)` 인덱스.
- `positioning_map_block`: `UNIQUE(positioning_map_id, block_id)`.
- `weekly_insight`: 사업부별 `UNIQUE(business_division, week_start)`와 별개로 `business_division IS NULL`인 전체 사업부 행은 `week_start`별 한 행만 허용하는 partial unique index를 둔다.
- `competitive_observation`: `UNIQUE(run_id, block_id, company_id, metric, query_tier)`. 재적재 시 행이 늘지 않게 하는 멱등 키다. AI 명세의 `(analysis_run, block, company, metric)`에 `query_tier`를 더한 이유는 뉴스가 X축에 카테고리 질의를, Y축에 기능 질의를 쓰기 때문이다. 두 질의는 문자열도 건수도 다르므로 한 행으로 합치면 `query_string`이 하나만 남아 좌표를 재현할 수 없다.
- `competitive_positioning_coordinate`: `UNIQUE(run_id, block_id)`.
- `competitive_observation_evidence`: `(observation_id, evidence_type, md5(url))` 표현식 unique index를 둔다. `url`이 `TEXT`라 원문 값 대신 digest를 인덱싱한다.
- 제품 관측 `1`의 공식 제품 근거 강제는 행 사이의 관계라 CHECK로 표현되지 않는다. 대신 `assert_competitive_product_evidence()` 함수를 스키마가 제공하며, 적재 트랜잭션이 COMMIT 직전에 `SELECT assert_competitive_product_evidence();`를 호출해 위반이 있으면 예외로 중단시킨다. 검증을 적재기 구현에 맡기면 확인을 빠뜨린 적재가 조용히 커밋된다.
- FK는 참조 무결성을 보장한다. 삭제 cascade 정책은 이 범위에서 정의하지 않는다.

## 데이터 의미와 저장 정책

### Enum 및 닫힌 목록

- `BusinessDivision`은 `LIVING_SOLUTION`(리빙솔루션), `KITCHEN_SOLUTION`(키친솔루션), `BUILTIN_COOKING`(빌트인쿠킹), `COMPONENT_SOLUTION`(부품솔루션) 네 코드다. Java enum과 DB CHECK로 이 목록만 허용한다. `User`·`WeeklyInsight`에서는 NULL을 허용하고, `Block`에서는 필수로 둔다.
- `PARTS_SOLUTION`은 과거 표기이며 새 데이터에 쓰지 않는다. 기존 값은 Flyway가 `COMPONENT_SOLUTION`으로 정규화한다.
- 나머지 문자열 분류값은 대문자 문자열을 저장하고 DB CHECK로 값 범위를 고정한다: `relation_type`(Python 전용), `BlockAxisAssessment.axis`, `BlockAxisAssessment.status`, `BlockEvidence.sourceType`, `Channel.type`.
- `MegaTrend`는 AI가 새 이름을 생성하지 않는 닫힌 목록이다. 초기 참조 데이터는 다음 8개를 Flyway로 삽입한다.

| code | name |
|---|---|
| `SINGLE_PERSON` | 1인 가구 |
| `PET` | 펫 |
| `WELLNESS` | 건강·웰니스 |
| `AGING` | 시니어·에이징 |
| `SMALL_SPACE` | 소형 주거·공간 효율 |
| `SUSTAINABILITY` | 친환경·지속가능성 |
| `SMART_HOME` | 스마트홈·자동화 |
| `PREMIUM_CARE` | 프리미엄 케어 |

- `Channel` 참조 데이터도 Flyway가 소유한다. Python과 공유하는 코드 목록은 다음 19개로 확정하며, 8개 `type`을 모두 덮는다. 애플리케이션은 임의 코드를 생성하지 않고, 목록에 없는 채널을 만나면 해당 근거를 저장하지 않고 실패로 기록한다.

| type | code | name |
|---|---|---|
| `SOCIAL` | `instagram` | 인스타그램 |
| `SOCIAL` | `youtube` | 유튜브 |
| `COMMUNITY` | `hacker_news` | 해커뉴스 |
| `COMMUNITY` | `github` | 깃허브 |
| `COMMUNITY` | `hugging_face` | 허깅페이스 |
| `COMMUNITY` | `naver_blog` | 네이버 블로그 |
| `COMMUNITY` | `community_forum` | 커뮤니티 포럼 |
| `SEARCH` | `naver_search` | 네이버 검색 |
| `COMMERCE` | `naver_shopping` | 네이버 쇼핑 |
| `COMMERCE` | `apple_app_store` | 앱스토어 |
| `NEWS` | `arxiv` | arXiv |
| `NEWS` | `web_article` | 웹 아티클 |
| `NEWS` | `naver_news` | 네이버 뉴스 |
| `CROWDFUNDING` | `wadiz` | 와디즈 |
| `CROWDFUNDING` | `kickstarter` | 킥스타터 |
| `AWARD` | `ces_innovation_award` | CES 혁신상 |
| `AWARD` | `red_dot` | 레드닷 |
| `EXHIBITION` | `ces` | CES |
| `EXHIBITION` | `ifa` | IFA |
- 나머지 문자열 분류값은 대문자 문자열을 저장하고 DB CHECK로 값 범위를 고정한다: `relation_type`(Python 전용), `Channel.type`.
- `MegaTrend`는 AI가 새 이름을 생성하지 않는 닫힌 목록이다. 초기 참조 데이터는 다음 8개를 Flyway로 삽입한다.

| code | name |
|---|---|
| `SINGLE_PERSON` | 1인 가구 |
| `PET` | 펫 |
| `WELLNESS` | 건강·웰니스 |
| `AGING` | 시니어·에이징 |
| `SMALL_SPACE` | 소형 주거·공간 효율 |
| `SUSTAINABILITY` | 친환경·지속가능성 |
| `SMART_HOME` | 스마트홈·자동화 |
| `PREMIUM_CARE` | 프리미엄 케어 |

### 채널 기준 데이터

- 초기 채널 데이터는 `instagram`, `youtube`, `naver_blog`, `x_twitter`, `reddit`, `web_article`, `naver_news` 7개다.
- `web_article`은 특정 플랫폼에 속하지 않는 독립 웹 아티클·블로그 원문을 담는 항목이다. 특정 호스트가 반복해서 쌓이면 별도 마이그레이션으로 전용 코드를 추가한다.
- `naver_news`는 NAVER 뉴스 검색에서 나온 근거를 담는다. 이 코드가 없어 뉴스 근거를 `web_article`이나 `naver_search`로 대체하면 서로 다른 수집 경로가 한 코드에 섞여 출처를 되짚을 수 없다.
- 3C 관측 근거는 `competitive_observation_evidence.evidence_type`으로 분류하며 `channel`을 쓰지 않는다. 관측 근거와 Block 근거는 저장 단위가 다르다.
- 3C 관측 상태(`competitive_observation.status`)에서 값을 가질 수 있는 것은 `COLLECTED`와 `EMPTY`뿐이다. 나머지 비수집 상태는 0건이 아니라 **모름**이며 `value`가 `NULL`이고 집계 분모에 넣지 않는다.
- `COLLECTED`도 `value = 0`을 가질 수 있다. 원문은 잡혔으나 회사 귀속 규칙을 적용한 결과가 0건인 관측이며, 중복 제거 전 행 수는 `row_count_raw`에 남는다. `EMPTY`는 질의·기간 기준 0건이다. **둘 다 측정된 0이고 비수집 상태의 `NULL`과 다르다.**
- `basis`와 `scale_patent`·`scale_news`를 DB에서 묶지 않는다. 측정하지 않은 지표도 실행이 상한 값을 남길 수 있다. 상한은 과거 좌표를 재현하기 위한 기록이고, 어떤 지표를 실제로 측정했는지는 `basis`가 말한다.
- 3C 좌표 판정(`competitive_positioning_coordinate.status`)과 좌표 유무는 CHECK로 일치시킨다. `READY`·`READY_PARTIAL_BASIS`는 X를 가지고, `LOW_ACTIVITY`는 X만 가지며 Y가 `NULL`이다. `PARTIAL`·`OUT_OF_SCOPE`·`NOT_COMPARABLE`은 X와 Y 모두 `NULL`이다.

### JSONB

- `Block.keywords`: 문자열 배열이며 기본값은 `[]`이다.
- 외부 수집 텍스트는 신뢰할 수 없는 데이터로 취급한다. JSON 내용을 지시문으로 해석하지 않는다.

### 시간·감사 컬럼

- 시간 타입은 모두 `TIMESTAMPTZ`이며 UTC 기준 instant로 읽고 쓴다. `week_start`만 `DATE`이고 월요일이어야 한다.
- Spring이 쓰는 `created_at`·`updated_at`은 JPA Auditing으로 관리한다. Python은 자신이 작성하는 필수 시간 값을 직접 채운다. DB trigger나 암묵적 timestamp default는 두지 않는다.
- `published_at`(원문 게시 시각), `collected_at`(수집 시각), `analyzed_at`(분석 확정 시각), `viewed_at`(사용자 조회 시각)은 서로 대체하지 않는다. 게시일을 알 수 없으면 `published_at = NULL`로 남긴다.

## 쓰기 책임

| 담당 | 쓰는 테이블 | 책임 |
|---|---|---|
| Python | `block`, `block_analysis`, `block_axis_assessment`, `block_evidence`, `block_mega_trend` | 수집·분석·AI 분류 결과를 저장한다. `block_analysis`는 조사 우선순위 데이터이고 사용자 표시 Overall의 원천이 아니다. 한 소스 실패가 다른 소스 저장을 중단시키지 않으며 수집 상태는 별도 수집 계약을 따른다. |
| Python | `block_detail_snapshot`, `block_customer_evidence_axis`, `block_customer_evidence`, `block_market_series`, `block_market_citation` | 블록 상세의 버전별 점수·근거·시장 시계열·시장 인용을 멱등하게 저장한다. Spring은 Block별 최대 `version`을 읽기만 하며, 그 값이 목록과 상세가 표시하는 Overall의 단일 원천이다. |
| Python | `competitive_positioning_run`, `competitive_company`, `competitive_observation`, `competitive_observation_evidence`, `competitive_positioning_coordinate` | 3C 관측과 좌표를 저장한다. Block 적재와 같은 방식으로 **멱등한 생성 SQL**을 만들고, 운영자가 `psql`로 실행한다. 파이프라인은 DB 드라이버를 직접 쓰지 않는다. |
| Spring | — | 3C 테이블에 쓰지 않는다. 좌표를 다시 계산하거나 보정하지 않고 조회만 한다. |
| Spring | `users`, `refresh_tokens`, `bookmark`, `comment`, `recent_block_view`, `positioning_map`, `positioning_map_block`, `weekly_insight` | 인증, 사용자 기능과 주간 요약을 저장한다. `block` 또는 `block_mega_trend`의 AI 분류를 재실행하거나 수정하지 않는다. |
| Flyway 초기 데이터 | `channel`, `mega_trend` | 참조 목록을 삽입·버전 관리한다. |

## 예외 처리

- 분류할 수 없거나 근거가 약한 Block은 `BlockMegaTrend` 연결 없이 저장하고 별도 미분류 수로 집계한다.
- AI가 반환한 `megaTrendCodes`에 없는 코드는 저장하지 않는다.
- `block_analysis.overall_score`가 NULL인 Block은 0점으로 바꾸지 않는다. 트리맵은 `sizeMetric.status=PENDING`, `fallback=UNIFORM`을 사용한다. 목록·상세의 표시 Overall과 목록 정렬은 이 값이 아니라 최신 `block_detail_snapshot.overall_score`를 쓴다.
- 수집 원문의 게시일을 알 수 없을 때 수집 시각으로 대체하지 않는다.
- 사용자 기능의 FK·unique·CHECK 위반은 DB 제약으로 거부하고, 컨트롤러가 내부 DB 예외 메시지를 그대로 응답하지 않는다.
- 3C 관측의 `value`가 `NULL`인 것은 0이 아니다. 조회에서 0으로 치환하거나 평균의 분모에 넣지 않는다.
- 제품 관측 `1`은 `OFFICIAL_PRODUCT` 근거 없이 저장하지 않는다. 적재 트랜잭션이 COMMIT 직전에 `assert_competitive_product_evidence()`를 호출하고, 위반이 있으면 예외로 중단한다.
- 서로 다른 `formula_version`의 좌표를 같은 지도에서 비교하지 않는다. 조회는 항상 실행 하나를 먼저 고른 뒤 그 실행의 좌표만 읽는다.

## Acceptance Criteria

- [ ] Flyway가 모든 표의 테이블·PK·FK·unique·CHECK·필수 인덱스를 생성하고 Hibernate `ddl-auto=validate`가 통과한다.
- [ ] 모든 PK가 DB identity로 발급되고 Python/Spring INSERT가 ID를 직접 지정하지 않는다.
- [ ] `BusinessDivision`은 `VARCHAR(30)` 예외로 유지되며 확정되지 않은 enum/코드 목록을 임의로 추가하지 않는다.
- [ ] 명세된 enum 허용값, score·좌표·display order 범위, 복합 unique, 전체 사업부 partial unique가 DB와 엔티티 양쪽에서 검증된다.
- [ ] JSONB 필드가 배열·객체 원형을 보존하고 `NULL`과 빈 배열의 의미가 구분된다.
- [ ] `created_at`/`updated_at` 감사와 Python 시간 컬럼 계약이 동작하며 `published_at`과 `collected_at`이 섞이지 않는다.
- [ ] 초기 `MegaTrend` 8개와 `Channel` 19개가 Flyway에 존재하고, 중복 코드·이름을 삽입할 수 없다.
- [ ] 같은 `external_key`를 가진 Block과 같은 `(block_id, source_type, source_url)` 근거의 중복 INSERT가 DB에서 거부되고, `external_key`가 NULL인 Spring 소유 Block은 영향을 받지 않는다.
- [ ] Python·Spring·Flyway 쓰기 책임이 분리되어 Spring이 Python 소유의 분류 결과를 수정하지 않는다.
- [ ] Testcontainers PostgreSQL에서 매핑·제약·초기 데이터·감사 시각을 검증하는 테스트가 통과한다.
- [ ] 3C 관측의 `value`가 `NULL`인 행이 0으로 해석되지 않고, `EMPTY`와 나머지 비수집 상태가 구분되어 저장된다.
- [ ] `formula_version`·`competitor_set_version`·`scale_patent`·`scale_news`·`basis`·`basis_weight`가 실행에 저장되어 과거 좌표를 재현할 수 있고 `READY`와 `READY_PARTIAL_BASIS`가 구분된다.
- [ ] 뉴스 관측이 카테고리 질의와 기능 질의를 각각 보존하고, 같은 실행을 다시 적재해도 관측·좌표 행이 늘지 않는다.
- [ ] 좌표 판정과 좌표 유무가 일치하며, `LOW_ACTIVITY`의 Y와 비교 불가 판정의 X·Y가 저장되지 않는다.
- [ ] 3C 테이블이 `block_analysis`·`block_axis_assessment`를 참조하지 않아 좌표가 5축 점수에 합산될 수 없다.
- [ ] 상세 스냅샷이 `(block_id, version)`으로 멱등 저장되고 기존 상세 API가 가장 큰 `version`만 조회한다.
- [ ] 목록 API가 상세와 같은 최신 스냅샷 행에서 점수를 읽어 두 응답의 표시 Overall이 일치하고, `block_analysis` 값을 표시 점수나 정렬 키로 쓰지 않는다.
- [ ] `READY` 상세 스냅샷은 필수 점수와 정확히 5개의 고객 근거 축을 가지며, `NOT_COMPARABLE`은 비교 불가 사유와 내부 검증 결과를 보존한다.

## 프로토타입 범위 밖

- 메가 트렌드 생성·수정 관리자 화면
- AI 분류 사유·프롬프트 이력 및 사람 수정 이력 저장
- Block당 3개 이상 MegaTrend 연결
- 다국어 MegaTrend 표시명
- 프런트 treemap 타일의 자동 계산 좌표 저장

## 블록 상세 프로토타입 스냅샷

`block_detail_snapshot`은 고객 근거(E5), 시장(M), fit(F), 경쟁공백, LG 기회도(O), 신규 Overall을 버전별로 저장한다. Block별 최대 `version` 한 건이 **사용자에게 표시하는 Overall의 단일 원천**이며 목록·상세 API가 같은 행을 읽는다. 이 테이블에는 `coverage` 컬럼이 없으므로 목록의 호환 필드 `coverage`는 `block_analysis`가 아니라 스냅샷 상태에서 결정된다.

`block_analysis`는 계속 적재되는 조사 우선순위 데이터다. `block_detail_snapshot`의 값을 덮어쓰지 않고, 화면이 표시하는 Overall이나 목록 정렬·표시 점수로도 쓰지 않는다. 두 테이블의 점수를 API에서 합치거나 서로 대체하지 않는다.

상세 응답의 `businessType`은 신규 스냅샷 컬럼이 아니라 기존 `block.business_division`을 그대로 읽는다. 따라서 리빙솔루션 코드는 기존과 동일한 `LIVING_SOLUTION`이며 `LIVING` 같은 별도 축약값을 만들지 않는다. 포지셔닝 맵 미리보기 좌표는 최신 상세 스냅샷의 `market_score`(X)와 `lg_opportunity_score`(Y)를 100으로 나눠 산출한다. 상세 `overall_score`와 5축 점수는 좌표에 쓰지 않는다. 저장 맵은 저장 시점 좌표를 `positioning_map_block.relative_x/relative_y`에 그대로 보존하며 재산출해도 바뀌지 않는다.

- `block_customer_evidence_axis`: 스냅샷별 고객 근거 5축과 표시 순서를 정규화한다.
- `block_customer_evidence`: 제목·날짜·요약·원본 URL과 AI가 판정한 출처 유형·역할·채널·canonical 중복 키를 보존한다. URL digest는 중복 인덱스에만 쓴다.
- `block_market_series`: 연도·값·단위와 표시 순서를 정규화한다.
- `block_market_citation`: 시장 범위 매핑·이전/현재 규모·각 성장률 중 어떤 원시 관측을 뒷받침하는지(`cited_for`)와 출처 URL·인용문을 정규화한다. 단일 `market_source_*`는 V9 호환 읽기 필드로 남기고, 신규 적재는 복수 인용을 이 테이블에 보존한다.
- `channels`는 문자열 배열 JSONB다. legacy `related_products`, `related_technologies`도 문자열 배열 JSONB이고 `internal_checks`는 객체 JSONB다. 개별 요소를 조회하지 않고 파이프라인 원형과 순서를 보존해야 하는 값만 JSONB로 둔다. V11 행의 API 응답은 이 legacy JSONB가 아니라 `block_lg_opportunity_observation`·`block_lg_opportunity_internal_check` 정규화 행에서 읽은 `{name,status,url}`·`{type,status,note}` 배열이다.

V11 `block_customer_evidence`는 legacy nullable 컬럼 `source_type`, `source_role`, `channel`,
`canonical_key`, `duplicate_of_canonical_key`를 추가한다. 신규 분류 행은 앞의 네 값이 모두 필수다.
`source_type`은 `COMMUNITY_POST`, `QA_POST`, `BLOG_POST`, `BLOG_REVIEW`, `MARKETPLACE_REVIEW`,
`VIDEO_REVIEW`, `NEWS_ARTICLE`, `OFFICIAL_PRODUCT`, `RESEARCH_PAPER`, `CODE_REPOSITORY`, `PATENT`,
`MARKET_REPORT` 중 하나고, `source_role`은 `DISCOVERY`, `INTERESTED`, `THIRD_PARTY` 중 하나다.
`display_group`과 집계값은 저장하지 않는다. V9/V10 행은 이 값을 추정 backfill하지 않는다.

Python은 이 테이블들을 `(block_id, version)` 기준으로 멱등 적재하고 `formula_version`, `dataset_version`, `analyzed_at`을 남긴다. Spring은 AI 원시 결과·점수의 재계산·결측 보정·AI 호출을 하지 않는다. 단, API 표시 계약인 `scopeLabel`, `growthRateChangePp`, `growthTrend`, `growthTrendLabel`은 저장된 원시값을 BE가 결정한다. 스키마와 제약은 PALGAM-BE Flyway가 단일 소유한다.

상태는 `PENDING/PARTIAL/READY/NOT_COMPARABLE`이다. 모든 점수의 `NULL`은 모름이고 실제 `0`과 다르다. `READY`가 요구하는 점수 집합은 행의 세대에 따라 다르다 — legacy(`gap_status IS NULL`) 행은 E5/M/F/경쟁공백/O/Overall을, V11(`gap_status IS NOT NULL`) 행은 E5/M/O/Overall을 모두 가져야 한다. `NOT_COMPARABLE`은 경쟁공백/O/Overall이 `NULL`이고 사유가 필수다. `historical_cagr`가 `NULL`이면 사유가 필수다.

`PENDING`은 E5/M/F/경쟁공백/O/Overall을 모두 `NULL`로 둔다. `PARTIAL`은 확인된 구성요소(E5·M·O)만 평균낸 잠정 Overall을 보존할 수 있고, 셋 모두 없을 때만 Overall은 `NULL`이다. M은 시장 상대점수 3개가 모두 있을 때만, Overall은 확인된 구성요소가 있을 때만 값을 가질 수 있도록 Flyway CHECK로 결측 대치를 차단한다. E5·M·O·Overall과 fit 점수는 모두 `0`~`100` 범위다.

경쟁공백과 `O`의 결합 규칙은 `gap_status`로 갈린다.

- `gap_status IS NULL`인 V9/V10 legacy 행은 당시 규칙을 그대로 유지한다. `ck_block_detail_snapshot_opportunity_inputs`가 `F`와 경쟁공백이 모두 있을 때만 `O`를 허용하며, `READY`도 `F`·3개 fit 원점수·경쟁공백을 모두 요구한다. V11 행은 `gap_status`가 채워져 이 분기를 타지 않고, `input_bundle_sha256`이 있는 행도 같은 제약에서 제외된다.
- 신규 V11 행은 `gap_status`가 `UNKNOWN`/`PROVISIONAL_GAP`/`CONFIRMED`이고, 공개 `O`(`lg_opportunity_score`)를 reviewed LG/경쟁사 capability evidence에서 **직접 확정해 저장**한다. `O = F × 경쟁공백 / 100`은 폐기된 산식이며 현재 V11 적재 규칙이 아니다. gap/O 진리표와 자식 관측 완결성은 `assert_block_lg_opportunity_provenance_complete()`가 검증한다.
- `F`(`fit_score`와 3개 fit 원점수)는 legacy 행의 필드로 남지만, V11 행에서 `O`의 산출 입력이 아니다.

### LG 기회 provenance·불변 적재 계약 (V11)

V11 Flyway는 `block_detail_snapshot.input_bundle_sha256 CHAR(64)`와
`canonical_content_sha256 CHAR(64)`를 함께 추가한다. 둘은 legacy V9/V10에는 모두 NULL이고
backfill하지 않는다. 새 V11 부모는 둘 다 소문자 SHA-256이며
`uq_block_detail_snapshot_block_input_bundle (block_id, input_bundle_sha256)`가 canonical input
identity를 하나의 역사적 부모와 version에만 연결한다. 새 identity는 기존 최대 version보다 큰 version으로
append한다. 기존 V11 부모와 자식은 UPDATE하지 않는다.

AI 생성 SQL은 INSERT 전에 다음 DB 소유 함수를 같은 transaction에서 호출한다.

```sql
SELECT verify_block_detail_snapshot_input_bundle(
  :block_id, :input_bundle_sha256, :canonical_content_sha256
);
```

반환한 id가 있으면 동일 content hash의 exact replay라서 어떤 INSERT도 하지 않는다. NULL이면 새 identity다.
같은 `(block_id, input_bundle_sha256)`와 다른 canonical content hash는 함수가 mutation 전에 예외를 낸다.
함수는 block별 advisory transaction lock으로 identity/version 배정을 직렬화한다.

`gap_status`는 NULL(legacy) 또는 `UNKNOWN`/`PROVISIONAL_GAP`/`CONFIRMED`다. row-local CHECK truth table은
다음과 같다.

| gap_status | competition_gap_score | lg_opportunity_score |
|---|---|---|
| NULL (legacy) | 기존 V9 규칙 | 기존 V9 규칙 |
| `UNKNOWN` | NULL | NULL |
| `PROVISIONAL_GAP` | 100 | 100 |
| `CONFIRMED` | 0 | 0/25/50/75/100 |

`block_lg_opportunity_observation`은 `observation_id`(AI가 결정한 문자열)를 포함하고
`UNIQUE(snapshot_id, observation_id)`를 갖는다. 컬럼은 `capability_taxonomy`, `company`,
`subject_kind`(`PRODUCT`/`TECHNOLOGY`), `name`, `observation_status`(`CONFIRMED`/`UNKNOWN`),
nullable `capability_match`, `url`, `retrieved_at`, nullable `document_sha256`, `review_version`, nullable `quote`,
`source_role`(`LG`/`COMPETITOR`), `competitor_slot`이다. `CONFIRMED`는 boolean capability match,
소문자 SHA-256, 비어 있지 않은 quote가 필수이며, `UNKNOWN`은 capability_match가 NULL이고 hash/quote는
NULL일 수 있다. URL·retrieved_at·source role은 두 상태 모두 보존한다. retrieval time은 속성이므로 같은 문서
hash도 나중 retrieval이면 별도 observation으로 보존할 수 있다.
경쟁사 slot은 1~4이고 snapshot별 중복될 수 없다.

`block_lg_opportunity_internal_check`은 `(snapshot_id, check_type)` 유일한 정규화된
`check_type/check_status/note`다. API는 observation의 PRODUCT/TECHNOLOGY를 각각
`{name,status,url}` 배열로, checks를 `{type,status,note}` 배열로 반환한다. legacy JSONB
`related_products`/`related_technologies`/`internal_checks`를 변환하거나 추정하지 않는다.

`PROVISIONAL_GAP`과 `CONFIRMED`의 child coverage는 row-local CHECK가 아닌 아래 transaction assertion이다.
둘 다 CONFIRMED LG와 fixed competitor slot 1~4의 CONFIRMED 관측이 모두 필요하다. `PROVISIONAL_GAP`은
LG match=false와 네 경쟁사 match=true를 정확히 요구하며 gap/O=100이다. `CONFIRMED`는 gap=0이고 LG direct
match=true면 O=0, 아니면 네 경쟁사 true 개수 × 25와 O가 정확히 일치해야 한다.

```sql
SELECT assert_block_lg_opportunity_provenance_complete();
```

AI 생성 SQL은 parent 및 모든 V11 자식을 쓴 뒤 COMMIT 직전에 이 함수와
`assert_block_customer_evidence_classification_complete()`를 호출한다. 후자는 같은
`(snapshot_id, canonical_key)`에 서로 다른 `source_type`이 저장되면 실패한다. Spring은
`THIRD_PARTY` 행만 canonical key로 중복 제거해 세며 URL·도메인·제목으로 유형을 추론하지 않는다.

### 시장 조사 원시 계약 (V10)

`market_research_status`는 상세의 점수 상태와 독립적인 AI 수집 완결성이다. `COMPLETE`/`PARTIAL`/`FAILED`만 허용하며 `PARTIAL`·`FAILED`는 비어 있지 않은 사유를 남긴다. `market_scope_type`은 AI 판정 `DIRECT`/`ADJACENT`/`UNRESOLVED`이고, AI는 각각에 대해 `market_taxonomy`, `market_mapping_level`, `market_mapping_rationale`을 저장한다. Spring이 자유 서술 `market_scope`를 이 enum으로 추정하지 않는다.

AI는 지역·ISO-4217 통화·기준 연도와 이전/현재 시장규모를 저장하고, 값이 없는 관측에는 항목별 missing reason을 남긴다. `historical_cagr`는 동일 범위의 실적 기간이 3년 이상일 때만 저장하며 `historical_cagr_period_years >= 3`을 DB가 강제한다. NULL이면 기존 `historical_cagr_note`가 이유다. `recent_growth`와 `forecast_cagr`가 NULL이면 각각 missing reason이 필수다. 어느 NULL도 0 또는 다른 CAGR로 대치하지 않는다.

`COMPLETE`/`PARTIAL` 시장 조사에는 범위 매핑 인용과 실제로 저장한 이전/현재 규모·성장률별 인용이 있어야 한다. 이 부모-자식 규칙은 `assert_block_market_research_complete()`가 검사하며, PALGAM-AI 적재 트랜잭션은 기존 `assert_block_detail_snapshot_complete()`에 이어 COMMIT 직전에 호출한다. `FAILED`는 원시 숫자가 없는 조사 실패이므로 출처를 가짜로 만들지 않고 실패 사유만 저장할 수 있다.

기존 V9 스냅샷은 범위 판정·수집 완결성·항목별 결측 사유를 소급해 알 수 없으므로 V10 컬럼을 NULL로 보존한다. 데이터 migration으로 `DIRECT`/`COMPLETE` 같은 AI 판정을 만들어 넣지 않는다. PALGAM-AI가 다음 새 `version`을 적재할 때만 V10 원시 계약을 채운다.

시장 점수의 재현을 위해 `market_size_relative_score`, `recent_growth_relative_score`, `forecast_growth_relative_score`도 스냅샷에 함께 저장한다. `READY` 스냅샷의 고객 근거 축은 정확히 5개여야 하며 AI 적재 트랜잭션은 COMMIT 직전에 `SELECT assert_block_detail_snapshot_complete();`를 호출한다.

## 관련 문서

- ERD 원문: 2026-09-12 작성 `PALGAM 프로토타입 ERD 명세`
- 최신 통합 관계도: [`docs/erd/palgam-integrated-erd.md`](../erd/palgam-integrated-erd.md)
- 공통 원칙: [`docs/GROUND_RULES.md`](../GROUND_RULES.md)
