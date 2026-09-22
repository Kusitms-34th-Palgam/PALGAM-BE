# 블록 조회 API 명세

> 시드 풀 목록·연관성 배지·상세 패널이 사용하는 Block 조회 계약이다.
> 모든 응답은 `ApiResponse` 형식인 `{ "success": true, "data": ... }`를 사용한다.
> 목록과 상세가 표시하는 Overall의 단일 원천은 Block별 최대 `version`의 `block_detail_snapshot`이며, 두 응답의 점수·상태 계약은 이 문서로 확정한다.

## 공통 규칙

- 세 엔드포인트 모두 **인증이 필요하다.** `SecurityConfig`의 `permitAll` 목록에 포함하지 않는다.
- Python 파이프라인이 저장한 `block`, `block_mega_trend`와 상세 스냅샷 테이블을 조회만 한다. `block_analysis`·`block_axis_assessment`는 조사 우선순위 데이터로 계속 적재되지만 이 세 엔드포인트는 표시 점수로 읽지 않는다. Spring은 수집·분석을 수행하지 않는다.
- **목록과 상세가 표시하는 Overall의 단일 원천은 Block별 최대 `version`의 `block_detail_snapshot`이다.** 두 API는 같은 행의 `overall_score`·`analyzed_at`을 읽으므로 같은 Block의 목록 점수와 상세 `overall.score`가 갈라지지 않는다.
- 상세 스냅샷이 없거나 `status`가 `READY`가 아니면 목록 `overallScore`는 `null`이고 `scoreStatus`는 `PENDING`이다.
- **`overallScore`가 `0.00`인 것과 `null`인 것은 다르다.** `0.00`은 측정된 값이고 `null`만 미산출이다. `score == null || score == 0` 같은 falsy 검사로 묶지 않는다.
- 목록 `coverage`는 상세 스냅샷에 대응 원시값이 없어 호환 필드로만 채운다. `READY`이면서 점수가 있으면 `1.00`, 그 외에는 `null`이다. `block_analysis.coverage`를 섞지 않는다.
- `block_analysis`는 조사 우선순위 데이터로 계속 적재되지만, 화면이 표시하는 Overall의 원천이 아니다.
- 응답 계약은 사업부(`businessDivision`) 기준이다. `relationType`은 어느 응답에도 내려가지 않는다. `block.relation_type` 컬럼은 Python 파이프라인 소유로 남아 있지만 Spring은 읽지 않는다.
- `bookmarked`, `commentCount`는 로그인 사용자 기준이다. 소유자 판단은 인증 컨텍스트로 하며 요청에서 `userId`를 받지 않는다.
- 존재하는 Block의 상세 조회가 200으로 완료되면 로그인 사용자와 Block 조합의 `recent_block_view`를 기록한다. 같은 조합을 다시 조회하면 행을 늘리지 않고 `viewedAt`만 최신 시각으로 갱신한다.
- 목록·개수 조회와 실패한 상세 조회는 최근 본 기록을 남기지 않는다. 최근 본의 보관 기간과 표시 개수는 `recent-signals` 기능에서 별도로 정한다.
- 시각은 ISO-8601 UTC 문자열로 반환한다.

---

## 1. 블록 목록 조회

### 1. API 설명

- **GET** `/api/blocks`
- 블록 목록을 페이지 단위로 조회한다. 각 블록의 기본 정보, 메가 트렌드, 점수 및 사용자 활동 정보를 반환한다. 점수는 상세와 같은 Block별 최대 `version` 상세 스냅샷의 원시값이다.

### 2. Query Params

| 필드명 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| page | `number` | N | 페이지 번호. 0부터 시작하며 기본값 `0` |
| size | `number` | N | 페이지당 조회 건수. 기본값 `20`, 최대 `100` |
| keyword | `string` | N | 제목 부분 일치 검색어. 대소문자 구분 없음. 생략하거나 빈 문자열이면 전체 목록 |

기본 정렬은 **상세와 같은 최신 상세 스냅샷** `overallScore`의 **내림차순**이다. `overallScore`가 `null`인 미산출 블록은 마지막에 둔다. 같은 점수는 `id` 내림차순으로 정렬한다. 페이지가 겹치거나 빠지지 않도록 이 순서를 고정한다.

### 3. Path Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 4. Request Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

- mock data

  ```json
  없음
  ```

### 5. Response Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| items | `Block[]` | 블록 목록 |
| items[].id | `number` | 블록 ID |
| items[].title | `string` | 블록 제목 |
| items[].summary | `string \| null` | 블록 요약 |
| items[].businessDivision | `string` | 사업부 코드 |
| items[].megaTrends | `MegaTrend[]` | 연결된 메가 트렌드 목록. 0~2개 |
| items[].megaTrends[].code | `string` | 메가 트렌드 코드 |
| items[].megaTrends[].name | `string` | 메가 트렌드명 |
| items[].keywords | `string[]` | 키워드 목록 |
| items[].overallScore | `number \| null` | Block별 최대 `version` `block_detail_snapshot`의 원시 `overall_score`. `0`~`100`. 스냅샷이 없거나 `READY`가 아니면 `null` |
| items[].coverage | `number \| null` | 호환 필드. `READY`이면서 점수가 있으면 `1.00`, 그 외에는 `null` |
| items[].scoreStatus | `string` | `READY`이면서 점수가 있으면 `SCORED`, 그 외에는 `PENDING`. 목록은 `PARTIAL`을 만들지 않는다 |
| items[].bookmarked | `boolean` | 로그인 사용자의 북마크 여부 |
| items[].commentCount | `number` | 댓글 수 |
| items[].analyzedAt | `string \| null` | 같은 상세 스냅샷의 `analyzed_at`. 스냅샷이 없으면 `null` |
| totalCount | `number` | 전체 블록 수 |
| page | `number` | 현재 페이지 번호 |
| size | `number` | 페이지당 조회 건수 |
| assessmentNotice | `null` | 기존 클라이언트 호환 필드. 조건과 무관하게 **항상 `null`** |

- mock data

  ```json
  {
    "success": true,
    "data": {
      "items": [
        {
          "id": 101,
          "title": "로봇팔을 탑재한 로봇청소기 — Roborock Saros Z70",
          "summary": "로봇팔로 물체를 옮기는 청소 기능을 조사한 후보입니다.",
          "businessDivision": "LIVING_SOLUTION",
          "megaTrends": [
            { "code": "SMART_HOME", "name": "스마트홈·자동화" }
          ],
          "keywords": ["로봇청소기", "로봇팔", "Saros Z70"],
          "overallScore": 74.17,
          "coverage": 1.00,
          "scoreStatus": "SCORED",
          "bookmarked": false,
          "commentCount": 0,
          "analyzedAt": "2026-09-14T03:30:00Z"
        },
        {
          "id": 99,
          "title": "분석 대기 중인 블록",
          "summary": "아직 상세 스냅샷이 저장되지 않았습니다.",
          "businessDivision": "LIVING_SOLUTION",
          "megaTrends": [],
          "keywords": ["분석 대기"],
          "overallScore": null,
          "coverage": null,
          "scoreStatus": "PENDING",
          "bookmarked": false,
          "commentCount": 0,
          "analyzedAt": null
        }
      ],
      "totalCount": 2,
      "page": 0,
      "size": 20,
      "assessmentNotice": null
    }
  }
  ```

---

## 2. 사업부별 블록 개수 조회

### 1. API 설명

- **GET** `/api/blocks/counts`
- 사업부별 블록 수를 조회한다. `business_division`은 NOT NULL이므로 미분류 집계 키가 없고 `counts`의 합은 `totalCount`와 같다.

### 2. Query Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 3. Path Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 4. Request Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

- mock data

  ```json
  없음
  ```

### 5. Response Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| totalCount | `number` | 전체 블록 수 |
| counts | `BusinessDivisionCount[]` | 사업부별 블록 수. 항상 4개 |
| counts[].businessDivision | `string` | `LIVING_SOLUTION` / `KITCHEN_SOLUTION` / `BUILTIN_COOKING` / `COMPONENT_SOLUTION` |
| counts[].count | `number` | 해당 사업부의 블록 수 |

- mock data

  ```json
  {
    "success": true,
    "data": {
      "totalCount": 45,
      "counts": [
        { "businessDivision": "LIVING_SOLUTION", "count": 18 },
        { "businessDivision": "KITCHEN_SOLUTION", "count": 12 },
        { "businessDivision": "BUILTIN_COOKING", "count": 9 },
        { "businessDivision": "COMPONENT_SOLUTION", "count": 6 }
      ]
    }
  }
  ```

---

## 3. 블록 상세 조회

### 1. API 설명

- **GET** `/api/blocks/{blockId}`
- 특정 블록의 고객 근거, 시장, LG 기회도 평가를 한 번에 조회한다. 카드 펼침·접힘은 프런트가 처리한다.
- Python이 저장한 최신 `block_detail_snapshot.version`을 조회한다. Spring은 AI 원시값과 점수를 재산출·보정하지 않지만, 시장 UI 계약인 범위/추이 표시 라벨과 `growthRateChangePp`는 원시값으로 결정해 반환한다.
- 이 `overall.score`는 **목록 `overallScore`와 같은 행**의 값이다. 화면이 표시하는 Overall의 단일 원천은 Block별 최대 `version`의 상세 스냅샷이며, 조사 우선순위 데이터인 `block_analysis.overall_score`는 목록도 상세도 표시 점수로 쓰지 않는다.
- 조회에 성공하면 해당 로그인 사용자의 최근 본 시각을 서버 현재 시각으로 저장하거나 갱신한다. 이 부수 효과는 응답 본문을 바꾸지 않는다.

### 2. Query Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 3. Path Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| blockId | `number` | 조회할 블록 ID |

### 4. Request Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

- mock data

  ```json
  없음
  ```

### 5. Response Body

최상위 필드는 `id`, `name`, `businessType`, `keywords`, `bookmarked`, `overall`, `customerEvidence`, `market`, `lgOpportunity`다.

`businessType`은 기존 클라이언트 계약이라 이름을 유지한다. 값은 기존 Block의 `business_division`이며
`LIVING_SOLUTION`, `KITCHEN_SOLUTION`, `BUILTIN_COOKING`, `COMPONENT_SOLUTION` 중 하나다.
화면 표시명이나 과거 축약 코드(`LIVING` 등)로 변환하지 않는다. 기존 리빙솔루션 Block은
상세에서도 정확히 `businessType: "LIVING_SOLUTION"`으로 반환한다. 신규 상세 테이블에
사업부 값을 중복 저장하거나 상세 상태에 따라 다른 코드를 만들지 않는다.

`overall.score`가 0~100인 것은 목록 `overallScore`도 같다. 두 값은 같은 스냅샷 행에서 읽는다.
`businessDivision`·`business_division` 같은 별칭 필드를 추가하지 않는다.

### 포지셔닝 맵 좌표와의 경계

상세 응답에는 포지셔닝 좌표를 추가하지 않는다. 이 API의 `overall.score`는 상세 평가 점수이며
포지셔닝 맵의 X/Y 축이 아니다. 포지셔닝 좌표는 기존 전용 API 계약을 그대로 유지한다.

- 미리보기·저장 맵 응답 필드는 계속 `relativeX`, `relativeY`다.
- `relativeX = 최신 block_detail_snapshot.market_score / 100`
- `relativeY = 최신 block_detail_snapshot.lg_opportunity_score / 100`
- 선택 Block 집합으로 재정규화하지 않으며 상세 Overall과 5축 점수를 좌표 계산에 사용하지 않는다.
- 저장 맵 상세는 `positioning_map_block.relative_x/relative_y`에 저장된 당시 값을 그대로 반환한다.

정확한 좌표 상태·null 정책은 `docs/specs/positioning-maps-api.md`를 따른다.

| 필드 | 타입 | 설명 |
|---|---|---|
| `bookmarked` | `boolean` | 로그인 사용자의 북마크 여부. 목록 응답의 `items[].bookmarked`와 같은 계약이며 요청에서 `userId`를 받지 않는다. 상세 스냅샷이 없는 Block도 항상 반환한다 |
| `overall` | `object` | `score`, `status`, `summary`. `score`는 `0`~`100` 또는 `null` |
| `customerEvidence` | `object \| null` | `score`, 5개 `axes`, `channels`, `sourceCounts`, `totalEvidenceCount`, 분류가 포함된 `evidence` |
| `market` | `object \| null` | 시장 원시 조사, 범위 판정, 성장 추이 및 출처. 상세 스냅샷이 있지만 시장 조사가 없으면 `null` |
| `lgOpportunity` | `object \| null` | `score`, `gapStatus`, `judgment`, 3개 fit, 사업·고객 과업·제품 공백·경쟁 활동, 관련 제품·기술, 내부 점검 결과. `relatedProducts`·`relatedTechnologies`는 `{name, status, url}` 배열, `internalChecks`는 `{type, status, note}` 배열 |

### LG 기회도 provenance API 계약 (V11)

V11 신규 스냅샷의 `lgOpportunity.gapStatus`는 `UNKNOWN`/`PROVISIONAL_GAP`/`CONFIRMED`다.
`UNKNOWN`은 `competitionGapScore`와 `score`가 모두 `null`, `PROVISIONAL_GAP`은 둘 다 100,
`CONFIRMED`는 competitionGapScore=0 및 score=0/25/50/75/100이다. Spring은 이 상태나 점수를 계산하지
않는다. V9/V10 legacy 행은 `gapStatus: null`이고 V11 정규화 자식이 없으므로 아래 세 배열이 빈 배열이다.

- `relatedProducts`, `relatedTechnologies`: 정렬된 `{name, status, url}` 배열이다. 관측의
  `PRODUCT`/`TECHNOLOGY` 종류와 저장된 `CONFIRMED`/`UNKNOWN` 상태·URL을 그대로 반환한다.
- `internalChecks`: `{type, status, note}` 배열이다. JSON 객체를 추정하거나 legacy JSONB를 변환하지 않는다.
- V11 상세 provenance(회사, capability taxonomy, quote, retrieval time, document hash, review version)는
  적재 감사용 DB 계약이며 이 응답에 노출하지 않는다.

상태는 `PENDING`, `PARTIAL`, `READY`, `NOT_COMPARABLE`이다. 이 상세 점수 상태와 시장 조사 수집 상태는 다른 개념이다.

| 스냅샷 `status` | 상세 `overall.score` | 목록 `overallScore`·`scoreStatus` |
|---|---|---|
| `READY` | `0`~`100` | 같은 값, `SCORED`, `coverage` `1.00` |
| `PARTIAL` | DB CHECK상 항상 `null` | `null`, `PENDING`, `coverage` `null` |
| `PENDING` | `null` | `null`, `PENDING`, `coverage` `null` |
| `NOT_COMPARABLE` | `null` | `null`, `PENDING`, `coverage` `null` |
| 스냅샷 없음 | `null` | `null`, `PENDING`, `coverage` `null` |

신규 상세가 없는 Block은 200으로 `overall.score=null`, `overall.status=PENDING`, 나머지 세 섹션은 `null`을 반환한다. 존재하지 않는 Block만 404 `BLOCK_001`이다.

### 고객 근거 출처 집계 계약 (V11)

AI는 고객 근거마다 `sourceType`, `sourceRole`, `channel`, `canonicalKey`와 선택적인
`duplicateOfCanonicalKey`를 저장한다. Spring은 URL·도메인·제목으로 이 값을 추론하지 않는다.
`displayGroup`은 저장하지 않고 다음 고정 매핑으로 응답한다.

| displayGroup | label | sourceType |
|---|---|---|
| `COMMUNITY` | 커뮤니티 | `COMMUNITY_POST`, `QA_POST`, `BLOG_POST` |
| `USER_REVIEW` | 사용 후기 | `BLOG_REVIEW`, `MARKETPLACE_REVIEW`, `VIDEO_REVIEW` |
| `PRODUCT_ARTICLE` | 제품 기사 | `NEWS_ARTICLE`, `OFFICIAL_PRODUCT` |
| `TECHNICAL` | 기술 근거 | `RESEARCH_PAPER`, `CODE_REPOSITORY`, `PATENT` |
| `MARKET` | 시장 자료 | `MARKET_REPORT` |

`sourceCounts`는 위 순서의 5개 그룹을 항상 모두 반환한다. 각 그룹의 `sourceTypes`는 실제 집계된
세부 유형만 enum 선언 순서로 반환한다. `sourceRole=THIRD_PARTY`인 문서만 세며 같은
`canonicalKey`는 원문 행을 삭제하지 않고 한 번만 센다. `totalEvidenceCount`는 5개 그룹 `count`의 합이다.
같은 스냅샷과 `canonicalKey`에 서로 다른 `sourceType`을 저장하면 적재 assertion이 실패한다.

V9/V10 legacy 근거는 신규 분류 컬럼을 `null`로 유지한다. 이 경우 `evidence[].sourceType`과
`displayGroup`은 `null`, `sourceCounts`는 5개 그룹 모두 `count: 0`, `totalEvidenceCount`는 0이다.
`channels`는 기존 수집 채널 목록으로 계속 반환하며 출처 집계로 대체하지 않는다.

### 시장성 API 계약

`market`이 존재할 때 다음 필드는 프런트가 계산하거나 문구를 분기하지 않고 그대로 사용한다.

| 필드 | 타입 | 의미 |
|---|---|---|
| `taxonomy` | `string \| null` | AI가 조사한 시장 taxonomy 원문. `failed` 조사에서는 범위를 확인하지 못했으면 `null`이며 임의 taxonomy를 만들지 않는다 |
| `mappingLevel`, `mappingRationale` | `string \| null` | 시드 제품에서 조사 시장으로 매핑한 수준과 근거. 원시 AI 판정이며, `failed` 조사에서는 확인하지 못했으면 `null`이다 |
| `scopeType` | `"direct" \| "adjacent" \| "unresolved" \| null` | AI의 시장 범위 판정. 기존 V9 행은 판단을 소급할 수 없어 `null`이다 |
| `scopeLabel` | `string \| null` | BE 표시 문구: `direct=일치하는 시장`, `adjacent=인접 시장 참고`, `unresolved=시장 범위 확인 중` |
| `researchStatus` | `"complete" \| "partial" \| "failed" \| null` | AI 조사 수집 완결성. 상세의 `overall.status`와 혼용하지 않는다 |
| `researchStatusReason` | `string \| null` | `partial`/`failed`인 조사 상태의 원인 |
| `geography`, `currency`, `baseYear` | `string \| null`, `string \| null`, `number \| null` | 시장 관측의 지역, ISO-4217 통화, 금액 기준 연도 |
| `previousSize`, `currentSize` | `Size \| null` | 각각 이전/현재 시장 규모의 `year/value/unit`. 값이 없는 것은 0이 아니다 |
| `historicalCagr` | `number \| null` | 동일 범위의 3년 이상 실적 데이터가 있을 때만 AI가 저장한다. forecast 값이나 0으로 대치하지 않는다 |
| `historicalCagrNote`, `*MissingReason` | `string \| null` | 원시 관측이 없을 때의 AI 제공 사유. `historicalCagrNote`는 기존 호환 필드다 |
| `growthRateChangePp` | `number \| null` | **BE 계산값**. `forecastCagr - recentGrowth`이며 단위는 %p |
| `growthTrend`, `growthTrendLabel` | `string \| null` | **BE 정책값/표시 문구**. 성장률 변화가 없으면 둘 다 `null` |
| `growthRateChangeUnavailableReason` | `string \| null` | `RECENT_GROWTH_MISSING` / `FORECAST_CAGR_MISSING` / `RECENT_AND_FORECAST_GROWTH_MISSING` |
| `citations` | `Citation[]` | 시장 범위·규모·성장률별 출처와 인용. `citedFor`, `sourceName`, `sourceUrl`, `citation`, `capturedAt`(AI 수집 시각)을 보존한다 |

`growthRateChangePp`는 `recentGrowth`와 `forecastCagr`가 **모두 실제 값**일 때만 계산한다. 한 값이라도 없으면 `null`이며 `growthRateChangeUnavailableReason`으로 직접 원인을 반환한다. `PARTIAL` 조사라도 두 값이 실제로 있으면 변화율을 계산할 수 있다. 수집 상태를 이유로 숫자를 감추거나 0으로 치환하지 않는다.

`growthTrend`는 시장 점수나 순위 산식이 아니라 UI 해석 전용 정책이다. `growthRateChangePp`가 `>= +5`면 `SHARPLY_ACCELERATING`(급가속), `+1 이상 ~ +5 미만`이면 `ACCELERATING`(가속), `-1 이상 ~ +1 미만`이면 `STEADY`(유지), `-5 초과 ~ -1 미만`이면 `DECELERATING`(둔화), `<= -5`면 `SHARPLY_DECELERATING`(급둔화)다. 경계값과 표시 문구의 소유자는 BE이며, 정책 변경은 이 Spec·BE 테스트·FE 표시를 함께 갱신한다.

### 산식과 결측

`E5`·`M`·`O`·`Overall`은 모두 `0`~`100`이다. Spring은 저장된 점수를 그대로 반환하고 재산출하지 않는다.

- `E5 = 고객 근거의 확인된 축 평균`
- `M = 0.50 × 시장규모 절대점수 + 0.25 × 최근성장 절대점수 + 0.25 × 전망성장 절대점수`
- `O = 공개 경쟁사 기능 확인 결과의 절대 기회도(0/25/50/75/100)`
- `Overall = mean(측정된 E5, M, O)`

V11 absolute-v2 스냅샷은 `O`(공개 `lgOpportunity.score`)를 **reviewed LG/경쟁사 capability evidence에서 직접 확정해 저장**한다. 적재 트랜잭션이 `assert_block_lg_opportunity_provenance_complete()`로 그 근거 완결성을 검증한다. **폐기된 `O = F × 경쟁공백 / 100`은 현재 V11 적재 규칙이 아니다.**

`gap_status IS NULL`인 V9/V10 legacy snapshot은 V11 provenance 자식이 없어 당시의 F 기반 적재 제약(`F`와 경쟁공백이 모두 있어야 `O`를 가진다)을 그대로 유지한다. `F`(`fit_score`·`technology_fit_score`·`customer_channel_fit_score`·`portfolio_fit_score`)는 legacy 행의 필드이며 신규 V11 행에서는 `O`의 산출 입력이 아니다. legacy 제약은 `persistence-erd.md`의 `블록 상세 프로토타입 스냅샷`·V11 절에 있다.

Python이 이 값을 산출해 저장하고 Spring은 그대로 반환한다. 결측을 0으로 대치하지 않는다. `PARTIAL`은 확인된 E5·M·O만 평균낸 잠정 Overall을 가질 수 있고, 셋 모두 없을 때만 Overall은 `null`이다. `READY`는 세 구성요소가 모두 있는 완결 상태다. 과거 CAGR을 구할 수 없으면 `historicalCagr=null`과 사유가 있는 `historicalCagrNote`를 함께 반환한다. 경쟁 비교가 불완전해 O가 `null`이어도 E5 또는 M이 있으면 PARTIAL Overall을 반환한다. `0.00`은 실제 측정값이다.

- mock data

  ```json
  {
    "success": true,
    "data": {
      "id": 101,
      "name": "로봇팔을 탑재한 로봇청소기",
      "businessType": "LIVING_SOLUTION",
      "keywords": ["로봇청소기", "로봇팔"],
      "bookmarked": true,
      "overall": {
        "score": 74.17,
        "status": "READY",
        "summary": "고객 근거와 시장 성장성, LG 기회도가 모두 확인됩니다."
      },
      "customerEvidence": {
        "score": 70.0,
        "axes": [
          {"name": "PAIN", "score": 70.0, "reason": "반복 근거 확인", "tone": "POSITIVE"},
          {"name": "ATTENTION", "score": 72.0, "reason": "관심 증가 확인", "tone": "POSITIVE"},
          {"name": "PRODUCT", "score": 68.0, "reason": "제품 사례 확인", "tone": "NEUTRAL"},
          {"name": "TECHNOLOGY", "score": 71.0, "reason": "기술 적용 가능성 확인", "tone": "POSITIVE"},
          {"name": "COMMITMENT", "score": 69.0, "reason": "구매 의향 근거 확인", "tone": "NEUTRAL"}
        ],
        "channels": ["naver_blog"],
        "evidence": [
          {
            "title": "사용자 불편 근거",
            "date": "2026-09-01",
            "summary": "청소 전 물체를 치우는 불편이 반복됩니다.",
            "url": "https://example.com/evidence"
          }
        ]
      },
      "market": {
        "score": 77.5,
        "name": "가정용 서비스 로봇 시장",
        "scope": "글로벌",
        "currentSize": {"year": 2025, "value": 123.45, "unit": "USD_MILLION"},
        "historicalCagr": null,
        "historicalCagrNote": "비교 가능한 과거 데이터 없음",
        "recentGrowth": 8.4,
        "recentGrowthPeriod": "2024-2025",
        "forecastCagr": 10.2,
        "series": [
          {"year": 2025, "value": 123.45, "unit": "USD_MILLION"}
        ],
        "source": {"name": "시장 보고서", "url": "https://example.com/market"}
      },
      "lgOpportunity": {
        "score": 75.0,
        "gapStatus": "CONFIRMED",
        "judgment": "시장 진입 검토",
        "technologyFit": 80.0,
        "customerChannelFit": 70.0,
        "portfolioFit": 65.0,
        "business": "생활가전",
        "customerTask": "청소 전 정리 자동화",
        "productGap": "물체 조작 기능 공백",
        "competitorActivity": "경쟁 제품 출시 증가",
        "relatedProducts": [{"name": "코드제로 로봇청소기", "status": "CONFIRMED", "url": "https://example.com/lg-product"}],
        "relatedTechnologies": [{"name": "장애물 인식", "status": "CONFIRMED", "url": "https://example.com/lg-technology"}],
        "internalChecks": [{"type": "competitorComparison", "status": "COMPLETE", "note": "LG 및 경쟁사 4곳 확인"}]
      }
    }
  }
  ```

---

## 목록 점수 데이터 의미

아래 값은 `GET /api/blocks` 목록의 점수 계약이다. 목록과 상세는 **같은 상세 스냅샷 행**을 표시 원천으로 쓰며, 조사 우선순위 데이터인 `block_analysis`와 합치지 않는다.

| 필드 | 의미 |
|---|---|
| `overallScore` 원천 | Block별 최대 `version` `block_detail_snapshot`의 `overall_score`. Spring은 재산출하지 않는다 |
| `overallScore = null` | 최신 상세 스냅샷이 없거나 그 `status`가 `READY`가 아님 |
| `overallScore = 0.00` | **측정된 값이다.** `READY`로 확정된 0점이며 `null`과 다르다 |
| `scoreStatus = PENDING` | 최신 상세 스냅샷이 없거나 `status`가 `READY`가 아니거나 점수가 `null` |
| `scoreStatus = SCORED` | `status`가 `READY`이고 점수가 있음. `coverage`도 `1.00` |
| `scoreStatus = PARTIAL` | 목록에서는 반환하지 않는다. `PARTIAL` 스냅샷은 점수를 표시하지 않고 `PENDING`으로 내려간다 |
| `coverage` | 호환 필드. `READY`이면서 점수가 있으면 `1.00`, 그 외에는 `null`. `block_analysis.coverage`를 섞지 않는다 |
| `analyzedAt` | 같은 상세 스냅샷의 `analyzed_at`. 스냅샷이 없으면 `null` |
| `overall.status` (상세) | 같은 스냅샷의 `status`. `PENDING`/`PARTIAL`/`READY`/`NOT_COMPARABLE` |
| `businessDivision` | Block의 사업부. NOT NULL이므로 미분류가 없다 |
| `axes[].score = null` | 근거 부족. 그 이유는 `status`가 구분한다 |
| `totalCount` (목록) | 전체 블록 수. 현재 페이지 건수가 아니다 |
| `totalCount` (개수 조회) | 전체 블록 수. `counts`의 합과 같다 |

### 목록 정렬

| 순서 | 기준 |
|---|---|
| 1 | 상세 스냅샷 점수가 있는 Block 먼저, 없는 Block 마지막 |
| 2 | 점수 내림차순 |
| 3 | 같은 점수는 Block `id` 내림차순 |

### `businessDivision` 코드

파이프라인과 API는 아래 4개 코드만 사용한다.

| 코드 | 의미 |
|---|---|
| `LIVING_SOLUTION` | 생활 솔루션 |
| `KITCHEN_SOLUTION` | 주방 솔루션 |
| `BUILTIN_COOKING` | 빌트인 조리 |
| `COMPONENT_SOLUTION` | 부품 솔루션 |

### 목록 안내 문구

`assessmentNotice`는 기존 클라이언트 호환 필드이며 **항상 `null`** 이다. 과거에 쓰던 목록 수준 문구 조건(전블록 `coverage < 1.00`, 미측정 축, `overallScore`가 `null`인 블록이 30% 이상)은 폐기했으며 조건표를 유지하지 않는다. 블록별 점수 설명이 필요하면 상세 `overall.summary`를 쓴다.

## 스키마 변경

이 기능은 Flyway 마이그레이션과 스키마 변경을 포함하지 않는다. 기존 `block_detail_snapshot`·`block_analysis` 구조를 그대로 조회한다. `block_analysis.coverage`는 조사 우선순위 데이터의 부분 점수 구분 용도로 V4에 추가된 컬럼이며 목록 호환 필드 `coverage`의 원천이 아니다. 스키마 변화가 없으므로 `persistence-erd.md`는 역할 구분(사용자 표시 Overall 원천은 상세 스냅샷)만 같은 PR에서 맞춘다.

## 예외 처리

| 상황 | 동작 |
|---|---|
| 결과 0건 | 200. `items: []`, `totalCount: 0` |
| 상세 스냅샷 없는 블록 | 200. `overall.status: "PENDING"`, 상세 섹션은 `null` |
| 존재하지 않는 `blockId` | 404 `BLOCK_001`. 최근 본 기록을 만들지 않음 |
| `page`·`size` 값이 유효 범위를 벗어남 | 400 `COMMON_001` |
| 인증 토큰이 없거나 유효하지 않음 | 401 `AUTH_002` |

### 오류 응답

| HTTP 상태 | 코드 | 조건 |
| --- | --- | --- |
| 400 | `COMMON_001` | `page`·`size` 등 쿼리 파라미터 값이 유효하지 않음 |
| 401 | `AUTH_002` | 인증이 필요하거나 토큰이 유효하지 않음 |
| 404 | `BLOCK_001` | 요청한 블록이 존재하지 않음 |

## 기존 목록 파이프라인과 합의된 사항

PALGAM-AI 파이프라인과 아래를 확정했다. 변경하려면 양쪽 합의가 필요하다.

- **사용자 표시 Overall의 단일 원천은 Block별 최대 `block_detail_snapshot.version`이다.** 목록과 상세가 같은 행을 읽는다.
- `overallScore`는 `0`~`100`이다. `0.00`은 측정값이고 `null`만 미산출이다.
- `block_analysis`는 조사 우선순위 데이터로 계속 적재·유지된다. 화면 표시 점수의 원천이 아니므로 목록 정렬·표시에 쓰지 않는다.
- `business_division`은 `LIVING_SOLUTION`/`KITCHEN_SOLUTION`/`BUILTIN_COOKING`/`COMPONENT_SOLUTION` 4종이다.
- 현재 적재 SQL은 Block 17건을 모두 저장한다. 3C 좌표에서만 제외되는 `NOT_COMPARABLE` 시드 3건도 발굴 후보로 노출하기 위해 `LIVING_SOLUTION`으로 저장한다. 이들은 `READY` 상세 스냅샷이 없어 목록에서 `overallScore: null`, `coverage: null`, `scoreStatus: PENDING`으로 정렬 마지막 그룹에 들어간다.
- `relation_type`은 현재 파이프라인이 전부 `NULL`로 저장하며 Spring 응답 계약에서는 사용하지 않는다.
- 상세 스냅샷 `version`의 탐색 기준은 항상 Block별 최댓값이다.
- `assessmentNotice`는 기존 클라이언트 호환 필드이며 항상 `null`이다. 서버는 목록 수준 안내 문구를 계산하지 않는다.

## 확정 필요

구현 전에 결론이 필요한 항목이다. 임의로 정하지 않는다.

1. **목록 필터** — 현재 계약에는 `page`·`size`·`keyword`만 있다. 기능명세서 [1.3.x], [1.4.1]의 사업부·연관성 필터는 후속 범위로 분리한다.

## Acceptance Criteria

- [ ] `GET /api/blocks`가 `page`·`size` 기본값 `0`·`20`으로 동작하고 `totalCount`가 전체 블록 수를 반환한다.
- [ ] `GET /api/blocks`의 각 항목 `overallScore`·`analyzedAt`이 그 Block의 최대 `version` `block_detail_snapshot` 값과 같고, `GET /api/blocks/{blockId}`의 `overall.score`와 일치한다.
- [ ] `READY` 상세 스냅샷이 없는 블록은 `scoreStatus: "PENDING"`, `overallScore: null`, `coverage: null`로 반환된다.
- [ ] `overallScore`가 `0.00`인 `READY` 스냅샷이 `PENDING`이 아니라 `SCORED`, `coverage: 1.00`으로 반환된다.
- [ ] `PARTIAL`·`NOT_COMPARABLE` 스냅샷이 목록에 `PARTIAL`을 만들지 않고 `PENDING`·`null` 점수로 반환된다.
- [ ] 목록 정렬이 상세 스냅샷 점수 내림차순, 점수 없는 블록 마지막, 같은 점수 `id` 내림차순으로 고정된다.
- [ ] `assessmentNotice`가 항상 `null`이고 목록 응답에 다른 안내 문구가 나타나지 않는다.
- [ ] `GET /api/blocks/counts`가 4개 사업부를 모두 반환하고, 0건 사업부도 생략하지 않으며, `counts`의 합이 `totalCount`와 같다.
- [ ] 목록·개수 응답 어느 곳에도 `relationType`이 나타나지 않는다.
- [ ] `GET /api/blocks/{blockId}`가 최신 고객 근거·시장·LG 기회도를 한 번에 반환하고, 최상위 `businessType`이 `block.business_division` 값이다.
- [ ] 시장 조사 범위(`direct`/`adjacent`/`unresolved`)와 조사 상태(`complete`/`partial`/`failed`)가 상세 점수 상태와 분리되어 반환된다.
- [ ] `growthRateChangePp`와 성장 추이·표시 문구는 BE가 계산하고, 원시 성장값이 하나라도 없으면 0 또는 forecast 값으로 대치하지 않는다.
- [ ] `relatedProducts`·`relatedTechnologies`가 `{name, status, url}` 배열로, `internalChecks`가 `{type, status, note}` 배열로 반환된다.
- [ ] 존재하는 Block의 상세 조회가 사용자·Block 조합당 최근 본 행을 하나만 만들고, 재조회 시 `viewedAt`만 갱신한다.
- [ ] 목록·개수 조회와 존재하지 않는 Block 상세 조회가 최근 본 기록을 만들거나 갱신하지 않는다.
- [ ] 상세 스냅샷이 없어도 200 `PENDING`으로 응답하며 `null`과 실제 0점이 구분된다.
- [ ] 존재하지 않는 `blockId`는 404 `BLOCK_001`을 반환한다.
- [ ] 위 동작이 DB fixture 기반 테스트로 검증되며 Python 파이프라인·외부 API·AI 호출 없이 통과한다.

## 관련 Decision

- `docs/decisions/001-python-collection-analysis-ownership.md`
- `docs/specs/persistence-erd.md`
