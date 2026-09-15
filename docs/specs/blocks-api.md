# 블록 조회 API 명세

> 시드 풀 목록·연관성 배지·상세 패널이 사용하는 Block 조회 계약이다.
> 모든 응답은 `ApiResponse` 형식인 `{ "success": true, "data": ... }`를 사용한다.

## 공통 규칙

- 세 엔드포인트 모두 **인증이 필요하다.** `SecurityConfig`의 `permitAll` 목록에 포함하지 않는다.
- Python 파이프라인이 저장한 `block`, `block_analysis`, `block_axis_assessment`, `block_mega_trend`를 조회만 한다. Spring은 수집·분석을 수행하지 않는다.
- `overallScore`는 Block의 **최신 `version`** `block_analysis` 값이다. 분석 이력이 없으면 `null`이며 `scoreStatus`가 `PENDING`이다.
- `relationType`이 `null`인 Block은 미분류다. 목록에서는 `null`로 내려가고, 개수 집계에서는 `UNCLASSIFIED`로 센다.
- `bookmarked`, `commentCount`는 로그인 사용자 기준이다. 소유자 판단은 인증 컨텍스트로 하며 요청에서 `userId`를 받지 않는다.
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
| size | `number` | N | 페이지당 조회 건수. 기본값 `20` |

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
| items[].overallScore | `number \| null` | 최신 분석의 종합 점수. 분석 전이면 `null` |
| items[].scoreStatus | `string` | 점수 상태. `PENDING` / `SCORED` |
| items[].bookmarked | `boolean` | 로그인 사용자의 북마크 여부 |
| items[].commentCount | `number` | 댓글 수 |
| items[].analyzedAt | `string \| null` | 최신 분석 완료 일시. 분석 전이면 `null` |
| totalCount | `number` | 전체 블록 수 |
| page | `number` | 현재 페이지 번호 |
| size | `number` | 페이지당 조회 건수 |
| assessmentNotice | `string \| null` | 목록 수준 안내 문구. 안내가 없으면 `null` |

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
          "businessDivision": "LIVING",
          "megaTrends": [
            { "code": "SMART_HOME", "name": "스마트홈·자동화" }
          ],
          "relationType": "INNOVATION",
          "keywords": ["로봇청소기", "로봇팔", "Saros Z70"],
          "overallScore": 82,
          "scoreStatus": "SCORED",
          "bookmarked": false,
          "commentCount": 0,
          "analyzedAt": "2026-09-14T03:30:00Z"
        }
      ],
      "totalCount": 1,
      "page": 0,
      "size": 20,
      "assessmentNotice": null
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
| overallScore | `number \| null` | 종합 점수 |
| scoreStatus | `string` | 점수 상태. `PENDING` / `SCORED` |
| bookmarked | `boolean` | 로그인 사용자의 북마크 여부 |
| commentCount | `number` | 댓글 수 |
| analysis | `Analysis \| null` | 최신 분석 정보. 분석 이력이 없으면 `null` |
| analysis.id | `number` | 분석 ID |
| analysis.version | `number` | 분석 버전 |
| analysis.analyzedAt | `string` | 분석 완료 일시 |
| analysis.overallScore | `number \| null` | 해당 분석의 종합 점수 |
| analysis.scoreStatus | `string` | 점수 상태 |
| analysis.lgConnection | `LgConnection \| null` | LG 관점 판단 결과 |
| analysis.lgConnection.type | `string` | 판단 배지. 값 목록 확정 필요 |
| analysis.lgConnection.ownedTechnologies | `string[]` | 보유 기술 설명 목록 |
| analysis.lgConnection.ownedProducts | `string[]` | 보유 제품 유무 설명 목록 |
| analysis.axes | `Axis[]` | 5축 평가 목록 |
| analysis.axes[].axis | `string` | `PAIN` / `ATTENTION` / `PRODUCT` / `TECHNOLOGY` / `COMMITMENT` |
| analysis.axes[].score | `number \| null` | 축별 점수. `1`~`4`. 근거 부족이면 `null` |
| analysis.axes[].status | `string` | 근거 상태. `UNASSESSED` / `INSUFFICIENT` / `SUPPORTED` / `MIXED` / `COUNTER_ONLY` |
| analysis.axes[].rationale | `string \| null` | 평가 근거 |
| analysis.whyTrending | `Evidence[]` | 트렌드 주목 근거 목록. 없으면 빈 배열 |
| analysis.whyTrending[].text | `string` | 근거 설명 |
| analysis.whyTrending[].sourceUrl | `string \| null` | 출처 URL |
| analysis.competitorStartup | `Evidence[]` | 경쟁사·스타트업 동향 목록. 없으면 빈 배열 |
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
      "businessDivision": "LIVING",
      "megaTrends": [
        { "code": "SMART_HOME", "name": "스마트홈·자동화" }
      ],
      "relationType": "INNOVATION",
      "keywords": ["로봇청소기", "로봇팔", "Saros Z70"],
      "overallScore": 82,
      "scoreStatus": "SCORED",
      "bookmarked": false,
      "commentCount": 0,
      "analysis": {
        "id": 1101,
        "version": 1,
        "analyzedAt": "2026-09-12T13:15:06Z",
        "overallScore": 82,
        "scoreStatus": "SCORED",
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
| `overallScore = null` | 아직 분석되지 않음. 0점이 아니다 |
| `scoreStatus = PENDING` | 최신 분석이 없거나 점수가 산출되지 않음. `overallScore`는 `null`이다 |
| `scoreStatus = SCORED` | 최신 분석에 점수가 있음 |
| `relationType = null` | 연관성 미분류. 개수 조회에서는 `UNCLASSIFIED`로 집계한다 |
| `axes[].score = null` | 근거 부족. 그 이유는 `status`가 구분한다 |
| `analysis = null` | 분석 이력이 없는 블록. 오류가 아니다 |
| `whyTrending = []` | 근거가 수집되지 않음. `null`과 구분한다 |
| `totalCount` (목록) | 전체 블록 수. 현재 페이지 건수가 아니다 |
| `totalCount` (개수 조회) | `UNCLASSIFIED`를 포함한 전체 블록 수. `counts`의 합과 같다 |

## 예외 처리

| 상황 | 동작 |
|---|---|
| 결과 0건 | 200. `items: []`, `totalCount: 0` |
| 분석 이력 없는 블록 상세 | 200. `analysis: null`, `scoreStatus: "PENDING"` |
| 댓글 없는 블록 | 200. `comments.items: []`, `comments.totalCount: 0` |
| 존재하지 않는 `blockId` | 404 `BLOCK_001` |
| `page`·`size` 값이 유효 범위를 벗어남 | 400 `COMMON_001` |
| 인증 토큰이 없거나 유효하지 않음 | 401 `AUTH_002` |

### 오류 응답

| HTTP 상태 | 코드 | 조건 |
| --- | --- | --- |
| 400 | `COMMON_001` | `page`·`size` 등 쿼리 파라미터 값이 유효하지 않음 |
| 401 | `AUTH_002` | 인증이 필요하거나 토큰이 유효하지 않음 |
| 404 | `BLOCK_001` | 요청한 블록이 존재하지 않음 |

## 확정 필요

구현 전에 결론이 필요한 항목이다. 임의로 정하지 않는다.

1. **`assessmentNotice`의 의미와 값** — 목록 응답 필드로 정의되어 있으나 어떤 조건에서 어떤 문구가 내려가는지 정해지지 않았다.
2. **`businessDivision` 코드 목록** — mock의 `LIVING`처럼 코드 체계로 쓰이지만, `persistence-erd.md`는 코드 목록이 확정될 때까지 `VARCHAR(30)`으로 두고 enum·CHECK를 추가하지 않기로 했다. **이슈 #14에서 확정한다.** 그 결과를 따른다.
3. **`lgConnection.type` 값 목록** — `OPPORTUNITY` 외 허용값과 판단 기준.
4. **`whyTrending`·`competitorStartup` JSON 구조** — `{ text, sourceUrl }` 형태를 Python 파이프라인 저장 계약으로 확정해야 한다. 현재 DB에는 구조 제약 없는 JSONB 배열이다.
5. **`comments.items` 요소 구조** — 작성자·내용·시각 필드와 조회 건수 상한. 별도 댓글 Spec으로 분리할지 함께 정한다.
6. **목록 정렬 기준과 필터** — 현재 계약에는 `page`·`size`만 있다. 기능명세서 [1.3.x], [1.4.1]의 사업부·연관성·검색 필터와 정렬은 후속 범위로 분리한다.

## Acceptance Criteria

- [ ] `GET /blocks`가 `page`·`size` 기본값 `0`·`20`으로 동작하고 `totalCount`가 전체 블록 수를 반환한다.
- [ ] 각 블록의 `overallScore`·`analyzedAt`은 해당 블록의 최신 `version` 분석만 사용한다.
- [ ] 분석이 없는 블록은 `scoreStatus: "PENDING"`, `overallScore: null`로 반환된다.
- [ ] `GET /blocks/counts`가 5개 유형을 모두 반환하고, 0건 유형도 생략하지 않으며, `counts`의 합이 `totalCount`와 같다.
- [ ] `relationType`이 `null`인 블록이 `UNCLASSIFIED`로만 집계된다.
- [ ] `GET /blocks/{blockId}`가 최신 분석·5축 평가·근거·댓글 정보를 함께 반환한다.
- [ ] 분석·댓글이 없어도 200으로 응답하며 `null`과 빈 배열이 구분된다.
- [ ] 존재하지 않는 `blockId`는 404 `BLOCK_001`을 반환한다.
- [ ] 위 동작이 DB fixture 기반 테스트로 검증되며 Python 파이프라인·외부 API·AI 호출 없이 통과한다.

## 관련 Decision

- `docs/decisions/001-python-collection-analysis-ownership.md`
- `docs/specs/persistence-erd.md`
