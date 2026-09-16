# 블록 조회 API 명세

> 시드 풀 목록·연관성 배지·상세 패널이 사용하는 Block 조회 계약이다.
> 모든 응답은 `ApiResponse` 형식인 `{ "success": true, "data": ... }`를 사용한다.

## 공통 규칙

- 세 엔드포인트 모두 **인증이 필요하다.** `SecurityConfig`의 `permitAll` 목록에 포함하지 않는다.
- Python 파이프라인이 저장한 `block`, `block_analysis`, `block_axis_assessment`, `block_mega_trend`를 조회만 한다. Spring은 수집·분석을 수행하지 않는다.
- `overallScore`는 Block의 **최신 `version`** `block_analysis` 값이다. 분석 이력이 없으면 `null`이며 `scoreStatus`가 `PENDING`이다.
- **`overallScore`가 `0.00`인 것과 `null`인 것은 다르다.** `0.00`은 측정된 값이고 `null`만 미산출이다. `score == null || score == 0` 같은 falsy 검사로 묶지 않는다.
- 점수는 **측정된 축만으로 계산한 부분 점수일 수 있다.** `coverage`가 계산에 포함된 축 가중치의 합(0.00~1.00)이며, `scoreStatus`가 이를 `PARTIAL`/`SCORED`로 구분한다.
- `relationType`이 `null`인 Block은 미분류다. 목록에서는 `null`로 내려가고, 개수 집계에서는 `UNCLASSIFIED`로 센다.
- `bookmarked`, `commentCount`는 로그인 사용자 기준이다. 소유자 판단은 인증 컨텍스트로 하며 요청에서 `userId`를 받지 않는다.
- 존재하는 Block의 상세 조회가 200으로 완료되면 로그인 사용자와 Block 조합의 `recent_block_view`를 기록한다. 같은 조합을 다시 조회하면 행을 늘리지 않고 `viewedAt`만 최신 시각으로 갱신한다.
- 목록·개수 조회와 실패한 상세 조회는 최근 본 기록을 남기지 않는다. 최근 본의 보관 기간과 표시 개수는 `recent-signals` 기능에서 별도로 정한다.
- 시각은 ISO-8601 UTC 문자열로 반환한다.

---

## 1. 블록 목록 조회

### 1. API 설명

- **GET** `/api/blocks`
- 블록 목록을 페이지 단위로 조회한다. 각 블록의 기본 정보, 연관성 유형, 메가 트렌드, 점수 및 사용자 활동 정보를 반환한다.

### 2. Query Params

| 필드명 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| page | `number` | N | 페이지 번호. 0부터 시작하며 기본값 `0` |
| size | `number` | N | 페이지당 조회 건수. 기본값 `20`, 최대 `100` |

기본 정렬은 최신 분석의 `overallScore` **내림차순**이다. `overallScore`가 `null`인 미산출 블록은 마지막에 둔다. 같은 점수는 `id` 내림차순으로 정렬한다. 페이지가 겹치거나 빠지지 않도록 이 순서를 고정한다.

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
| items[].relationType | `string \| null` | 연관성 유형. 미분류면 `null` |
| items[].keywords | `string[]` | 키워드 목록 |
| items[].overallScore | `number \| null` | 최신 분석의 종합 점수. `0`~`100`. 미산출이면 `null` |
| items[].coverage | `number \| null` | 점수 계산에 포함된 축 가중치의 합. `0.00`~`1.00`. 점수가 `null`이면 `null` |
| items[].scoreStatus | `string` | 점수 상태. `PENDING` / `PARTIAL` / `SCORED` |
| items[].bookmarked | `boolean` | 로그인 사용자의 북마크 여부 |
| items[].commentCount | `number` | 댓글 수 |
| items[].analyzedAt | `string \| null` | 최신 분석 완료 일시. 분석 전이면 `null` |
| totalCount | `number` | 전체 블록 수 |
| page | `number` | 현재 페이지 번호 |
| size | `number` | 페이지당 조회 건수 |
| assessmentNotice | `string \| null` | 목록 수준 안내 문구. 조건은 아래 "목록 안내 문구" 참고. 해당 없으면 `null` |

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
          "relationType": "INNOVATION",
          "keywords": ["로봇청소기", "로봇팔", "Saros Z70"],
          "overallScore": 54.76,
          "coverage": 0.7,
          "scoreStatus": "PARTIAL",
          "bookmarked": false,
          "commentCount": 0,
          "analyzedAt": "2026-09-14T03:30:00Z"
        },
        {
          "id": 99,
          "title": "분석 대기 중인 블록",
          "summary": "아직 분석 결과가 저장되지 않았습니다.",
          "businessDivision": "LIVING_SOLUTION",
          "megaTrends": [],
          "relationType": null,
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
      "assessmentNotice": "현재 점수는 일부 축만 측정한 조사 우선순위입니다. 완결된 사업성 점수가 아닙니다."
    }
  }
  ```

---

## 2. 연관성 유형별 블록 개수 조회

### 1. API 설명

- **GET** `/api/blocks/counts`
- LG 연관성 유형별 블록 수를 조회한다. 아직 연관성 유형이 정해지지 않은 블록은 `UNCLASSIFIED`로 집계한다.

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
| counts | `RelationTypeCount[]` | 연관성 유형별 블록 수 |
| counts[].relationType | `string` | `FUTURE` / `INNOVATION` / `STABLE` / `EXPANSION` / `UNCLASSIFIED` |
| counts[].count | `number` | 해당 유형의 블록 수 |

- mock data

  ```json
  {
    "success": true,
    "data": {
      "totalCount": 45,
      "counts": [
        { "relationType": "FUTURE", "count": 8 },
        { "relationType": "INNOVATION", "count": 12 },
        { "relationType": "STABLE", "count": 10 },
        { "relationType": "EXPANSION", "count": 9 },
        { "relationType": "UNCLASSIFIED", "count": 6 }
      ]
    }
  }
  ```

---

## 3. 블록 상세 조회

### 1. API 설명

- **GET** `/api/blocks/{blockId}`
- 특정 블록의 상세 정보와 최신 분석 결과, 축별 평가, 트렌드 근거 및 댓글 정보를 조회한다.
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

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| id | `number` | 블록 ID |
| title | `string` | 블록 제목 |
| summary | `string \| null` | 블록 요약 |
| businessDivision | `string` | 사업부 코드 |
| megaTrends | `MegaTrend[]` | 연결된 메가 트렌드 목록 |
| relationType | `string \| null` | 연관성 유형 |
| keywords | `string[]` | 키워드 목록 |
| overallScore | `number \| null` | 종합 점수. `0`~`100` |
| coverage | `number \| null` | 점수 계산에 포함된 축 가중치의 합 |
| scoreStatus | `string` | 점수 상태. `PENDING` / `PARTIAL` / `SCORED` |
| bookmarked | `boolean` | 로그인 사용자의 북마크 여부 |
| commentCount | `number` | 댓글 수 |
| analysis | `Analysis \| null` | 최신 분석 정보. 분석 이력이 없으면 `null` |
| analysis.id | `number` | 분석 ID |
| analysis.version | `number` | 분석 버전 |
| analysis.analyzedAt | `string` | 분석 완료 일시 |
| analysis.overallScore | `number \| null` | 해당 분석의 종합 점수 |
| analysis.coverage | `number \| null` | 점수 계산에 포함된 축 가중치의 합 |
| analysis.scoreStatus | `string` | 점수 상태 |
| analysis.lgConnection | `LgConnection \| null` | LG 관점 판단 결과. 아직 판단하지 않았으면 `null`. **빈 객체를 쓰지 않는다** |
| analysis.lgConnection.type | `string` | 기회·위협 판단 배지. `relationType`과 **다른 개념**이다. 값 목록 확정 필요 |
| analysis.lgConnection.ownedTechnologies | `string[]` | 보유 기술 설명 목록 |
| analysis.lgConnection.ownedProducts | `string[]` | 보유 제품 유무 설명 목록 |
| analysis.axes | `Axis[]` | 5축 평가 목록 |
| analysis.axes[].axis | `string` | `PAIN` / `ATTENTION` / `PRODUCT` / `TECHNOLOGY` / `COMMITMENT` |
| analysis.axes[].score | `number \| null` | 축별 점수. `1`~`4`. 근거 부족이면 `null` |
| analysis.axes[].status | `string` | 근거 상태. `UNASSESSED` / `INSUFFICIENT` / `SUPPORTED` / `MIXED` / `COUNTER_ONLY` |
| analysis.axes[].rationale | `string \| null` | 평가 근거 |
| analysis.whyTrending | `Evidence[]` | 트렌드 주목 근거 목록. **판정된 축마다 최대 1개**이며 0~5개. 없으면 빈 배열 |
| analysis.whyTrending[].text | `string` | 근거 설명 |
| analysis.whyTrending[].sourceUrl | `string \| null` | 출처 URL. 여러 근거를 종합한 서술이면 `null` |
| analysis.competitorStartup | `Evidence[]` | 경쟁사·스타트업 동향 목록. **현재 파이프라인은 전부 빈 배열을 저장한다** |
| analysis.competitorStartup[].text | `string` | 동향 설명 |
| analysis.competitorStartup[].sourceUrl | `string \| null` | 출처 URL |
| comments | `Comments` | 댓글 정보 |
| comments.totalCount | `number` | 전체 댓글 수 |
| comments.items | `Comment[]` | 댓글 목록 |

- mock data

  ```json
  {
    "success": true,
    "data": {
      "id": 101,
      "title": "로봇팔을 탑재한 로봇청소기 — Roborock Saros Z70",
      "summary": "로봇팔로 물체를 옮기는 청소 기능을 조사한 후보입니다.",
      "businessDivision": "LIVING_SOLUTION",
      "megaTrends": [
        { "code": "SMART_HOME", "name": "스마트홈·자동화" }
      ],
      "relationType": "INNOVATION",
      "keywords": ["로봇청소기", "로봇팔", "Saros Z70"],
      "overallScore": 54.76,
      "coverage": 0.7,
      "scoreStatus": "PARTIAL",
      "bookmarked": false,
      "commentCount": 0,
      "analysis": {
        "id": 1101,
        "version": 4,
        "analyzedAt": "2026-09-12T13:15:06Z",
        "overallScore": 54.76,
        "coverage": 0.7,
        "scoreStatus": "PARTIAL",
        "lgConnection": {
          "type": "OPPORTUNITY",
          "ownedTechnologies": [
            "히트펌프 저온건조 기술 (트롬 건조기 라인 적용 중)"
          ],
          "ownedProducts": [
            "없음. 신발 전용 소형 건조기 제품은 아직 없음"
          ]
        },
        "axes": [
          {
            "axis": "PAIN",
            "score": 3,
            "status": "SUPPORTED",
            "rationale": "신발 건조 불편 언급이 커뮤니티에서 반복 확인된다."
          }
        ],
        "whyTrending": [
          {
            "text": "러닝·아웃도어 인구 증가로 신발 관리 니즈가 확대.",
            "sourceUrl": "https://example.com/source-1"
          }
        ],
        "competitorStartup": [
          {
            "text": "N사, UV 살균 기능 신발건조기 출시",
            "sourceUrl": "https://example.com/competitor-n"
          },
          {
            "text": "스타트업 D, 신발 전용 미니 드라이 목표액 320% 달성",
            "sourceUrl": "https://example.com/startup-d"
          }
        ]
      },
      "comments": {
        "totalCount": 0,
        "items": []
      }
    }
  }
  ```

---

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `overallScore = null` | 점수를 산출하지 않음. Pain 축이 미판정이거나 Technology 축이 반증만인 경우 |
| `overallScore = 0.00` | **측정된 값이다.** 제조사 주장만 확인된 상태이며 `null`과 다르다 |
| `scoreStatus = PENDING` | 최신 분석이 없거나 `overallScore`가 `null` |
| `scoreStatus = PARTIAL` | 점수가 있고 `coverage < 1.00`. 일부 축만 측정한 부분 점수다 |
| `scoreStatus = SCORED` | 점수가 있고 `coverage = 1.00`. 5축이 모두 측정됨 |
| `coverage` | 점수 계산에 포함된 축 가중치의 합. 미측정 축은 0으로 치환하지 않고 분자·분모 양쪽에서 제외한다 |
| `relationType = null` | 연관성 미분류. 개수 조회에서는 `UNCLASSIFIED`로 집계한다 |
| `axes[].score = null` | 근거 부족. 그 이유는 `status`가 구분한다 |
| `analysis = null` | 분석 이력이 없는 블록. 오류가 아니다 |
| `whyTrending = []` | 근거가 수집되지 않음. `null`과 구분한다 |
| `lgConnection = null` | 아직 판단하지 않음. 빈 객체는 "판단했으나 내용 없음"이라 의미가 다르므로 쓰지 않는다 |
| `totalCount` (목록) | 전체 블록 수. 현재 페이지 건수가 아니다 |
| `totalCount` (개수 조회) | `UNCLASSIFIED`를 포함한 전체 블록 수. `counts`의 합과 같다 |

### `businessDivision` 코드

파이프라인과 API는 아래 4개 코드만 사용한다.

| 코드 | 의미 |
|---|---|
| `LIVING_SOLUTION` | 생활 솔루션 |
| `KITCHEN_SOLUTION` | 주방 솔루션 |
| `BUILTIN_COOKING` | 빌트인 조리 |
| `COMPONENT_SOLUTION` | 부품 솔루션 |

### 목록 안내 문구

`assessmentNotice`는 아래 조건을 순서대로 검사해 **가장 먼저 걸리는 하나**를 반환한다. 해당 없으면 `null`이다.

| 순서 | 조건 | 문구 |
|---|---|---|
| 1 | 목록의 모든 블록이 `coverage < 1.00` | 현재 점수는 일부 축만 측정한 조사 우선순위입니다. 완결된 사업성 점수가 아닙니다. |
| 2 | 특정 축이 전 블록에서 미측정 | {축} 축은 아직 근거를 수집하지 못했습니다. |
| 3 | `overallScore`가 `null`인 블록이 전체의 30% 이상 | 일부 블록은 Pain 근거가 없어 점수를 산출하지 않았습니다. |

## 스키마 변경

이 기능은 Flyway 마이그레이션 1건을 포함한다. `persistence-erd.md`를 같은 PR에서 갱신한다.

| 테이블 | 컬럼 | 정의 |
|---|---|---|
| `block_analysis` | `coverage` | `NUMERIC(3,2)` NULL, `0.00`~`1.00` CHECK. 점수 계산에 포함된 축 가중치의 합 |

`coverage` 없이는 부분 점수와 완결 점수를 구분할 수 없어 화면이 부분 점수를 완결된 사업성 점수로 표시하게 된다.

## 예외 처리

| 상황 | 동작 |
|---|---|
| 결과 0건 | 200. `items: []`, `totalCount: 0` |
| 분석 이력 없는 블록 상세 | 200. `analysis: null`, `scoreStatus: "PENDING"` |
| `lgConnection`이 아직 없음 | 200. `analysis.lgConnection: null` |
| 댓글 없는 블록 | 200. `comments.items: []`, `comments.totalCount: 0` |
| 존재하지 않는 `blockId` | 404 `BLOCK_001`. 최근 본 기록을 만들지 않음 |
| `page`·`size` 값이 유효 범위를 벗어남 | 400 `COMMON_001` |
| 인증 토큰이 없거나 유효하지 않음 | 401 `AUTH_002` |

### 오류 응답

| HTTP 상태 | 코드 | 조건 |
| --- | --- | --- |
| 400 | `COMMON_001` | `page`·`size` 등 쿼리 파라미터 값이 유효하지 않음 |
| 401 | `AUTH_002` | 인증이 필요하거나 토큰이 유효하지 않음 |
| 404 | `BLOCK_001` | 요청한 블록이 존재하지 않음 |

## 파이프라인과 합의된 사항

PALGAM-AI 파이프라인과 아래를 확정했다. 변경하려면 양쪽 합의가 필요하다.

- `whyTrending`·`competitorStartup`은 `[{ text, sourceUrl }]` 배열이다. `sourceUrl`은 nullable이다.
- `competitorStartup`은 현재 전 블록이 빈 배열이다. 화면은 이 섹션이 비는 것을 전제한다.
- `lgConnection`은 현재 전 블록이 `null`이다. 없을 때 빈 객체를 쓰지 않는다.
- `overallScore`는 `0`~`100`이며 측정된 축만으로 계산한다. `0.00`은 측정값이고 `null`만 미산출이다.
- `business_division`은 `LIVING_SOLUTION`/`KITCHEN_SOLUTION`/`BUILTIN_COOKING`/`COMPONENT_SOLUTION` 4종이다.
- 현재 적재 SQL은 Block 17건을 모두 저장한다. 3C 좌표에서만 제외되는 `NOT_COMPARABLE` 시드 3건도 발굴 후보로 노출하기 위해 `LIVING_SOLUTION`으로 저장하며, 최신 분석은 `overallScore: null`, `coverage: null`, 5축 `UNASSESSED`다.
- `relation_type`은 현재 파이프라인이 전부 `NULL`로 저장한다. 개수 조회는 당분간 전부 `UNCLASSIFIED`로 나온다.
- 분석 `version`은 산식 버전과 1:1이며 현재 `4`다. 조회는 항상 최신 `version`을 쓴다.

## 확정 필요

구현 전에 결론이 필요한 항목이다. 임의로 정하지 않는다.

1. **`lgConnection.type` 값 목록** — 기능명세서 [3.2.1]의 "기회/위협 등 판단 배지"에 해당하며, 같은 문서에서 배지 기준이 미확정(🔶OPEN)이다. `relationType`(`FUTURE`/`INNOVATION`/`STABLE`/`EXPANSION`)과 **다른 축의 판단**이므로 어휘가 겹치지 않아야 한다.
2. **`comments.items` 요소 구조** — 작성자·내용·시각 필드와 조회 건수 상한. 별도 댓글 Spec으로 분리할지 함께 정한다.
3. **목록 필터** — 현재 계약에는 `page`·`size`만 있다. 기능명세서 [1.3.x], [1.4.1]의 사업부·연관성·검색 필터는 후속 범위로 분리한다.

## Acceptance Criteria

- [ ] `GET /api/blocks`가 `page`·`size` 기본값 `0`·`20`으로 동작하고 `totalCount`가 전체 블록 수를 반환한다.
- [ ] 각 블록의 `overallScore`·`analyzedAt`은 해당 블록의 최신 `version` 분석만 사용한다.
- [ ] 분석이 없는 블록은 `scoreStatus: "PENDING"`, `overallScore: null`로 반환된다.
- [ ] `overallScore`가 `0.00`인 블록이 `PENDING`이 아니라 점수 있는 상태로 반환된다.
- [ ] `coverage < 1.00`이면 `PARTIAL`, `= 1.00`이면 `SCORED`로 반환된다.
- [ ] `GET /api/blocks/counts`가 5개 유형을 모두 반환하고, 0건 유형도 생략하지 않으며, `counts`의 합이 `totalCount`와 같다.
- [ ] `relationType`이 `null`인 블록이 `UNCLASSIFIED`로만 집계된다.
- [ ] `GET /api/blocks/{blockId}`가 최신 분석·5축 평가·근거·댓글 정보를 함께 반환한다.
- [ ] 존재하는 Block의 상세 조회가 사용자·Block 조합당 최근 본 행을 하나만 만들고, 재조회 시 `viewedAt`만 갱신한다.
- [ ] 목록·개수 조회와 존재하지 않는 Block 상세 조회가 최근 본 기록을 만들거나 갱신하지 않는다.
- [ ] 분석·댓글이 없어도 200으로 응답하며 `null`과 빈 배열이 구분된다.
- [ ] 존재하지 않는 `blockId`는 404 `BLOCK_001`을 반환한다.
- [ ] 위 동작이 DB fixture 기반 테스트로 검증되며 Python 파이프라인·외부 API·AI 호출 없이 통과한다.

## 관련 Decision

- `docs/decisions/001-python-collection-analysis-ownership.md`
- `docs/specs/persistence-erd.md`
