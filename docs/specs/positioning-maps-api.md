# 포지셔닝 맵 API 명세

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

사용자가 Block을 2~10개 골라 경쟁 포지셔닝 좌표 위에 배치하고, 그 배치를 이름 있는 맵으로 저장·조회·수정·삭제하는 계약이다.
모든 응답은 `ApiResponse` 형식인 `{ "success": true, "data": ... }`를 사용한다.

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/positioning-maps/preview` | 미리보기 생성. 저장하지 않는다 |
| POST | `/api/positioning-maps` | 맵 저장 |
| GET | `/api/positioning-maps` | 저장한 맵 목록 조회 |
| GET | `/api/positioning-maps/{mapId}` | 저장한 맵 상세 조회 |
| PATCH | `/api/positioning-maps/{mapId}` | 맵 이름 수정 |
| DELETE | `/api/positioning-maps/{mapId}` | 맵 삭제 |

## 공통 규칙

- 여섯 엔드포인트 모두 **인증이 필요하다.** `SecurityConfig`의 `permitAll` 목록에 포함하지 않는다.
- 저장 맵은 **소유자 본인만** 조회·수정·삭제할 수 있다. 소유자 판단은 인증 컨텍스트로 하며 요청에서 `userId`를 받지 않는다.
- 좌표는 Python 파이프라인이 산출·적재한 최신 Block 상세 스냅샷의 시장성과 LG 기회도를 **조회만** 한다. Spring은 수집·분석·외부 API·AI 호출을 수행하지 않는다.
- 시각은 ISO-8601 UTC 문자열로 반환한다.
- 삭제 응답은 `data`를 포함하지 않는다. `ApiResponse.ok()`를 쓴다.

## 좌표

좌표는 Block별 최신 `block_detail_snapshot`을 사용한다. 최신은 가장 큰 `version`이며 같은 version이 중복되면 가장 큰 `id` 한 건을 선택한다.

| 축 | 원본 값 | 의미 | API 값 |
|---|---|---|---|
| X | 최신 `block_detail_snapshot.market_score` (0~100) | 시장성 점수 | `relativeX = marketScore / 100` |
| Y | 최신 `block_detail_snapshot.lg_opportunity_score` (0~100) | LG 기회도 점수 | `relativeY = lgOpportunityScore / 100` |

`NUMERIC(7,6)` 컬럼에 맞춰 소수점 여섯 자리로 반올림해 저장한다.

### 선택 집합 안에서 재정규화하지 않는다

X와 Y는 이미 0~100으로 산출된 **절대 점수**다. 선택한 Block 집합 안에서 min-max를 다시 적용하지 않는다.

집합 내 재정규화를 하면 같은 Block이 함께 고른 Block에 따라 다른 위치로 이동한다. 그러면 좌표가 "이 Block이 어디에 있는가"가 아니라 "사용자가 무엇을 함께 골랐는가"를 측정하게 되고, 우상단을 화이트스페이스로 읽는 해석이 성립하지 않는다.

### 다른 점수와 섞지 않는다

- 5축 평가(`PAIN`/`ATTENTION`/`PRODUCT`/`TECHNOLOGY`/`COMMITMENT`)와 `overallScore`는 좌표 계산에 사용하지 않는다.
- `overallScore`는 버블 크기와 정렬 보조값으로만 쓴다. 좌표축이 아니다.
- **X와 Y를 곱한 단일 순위 점수를 만들지 않는다.** 두 축은 서로 다른 것을 측정하므로, 곱하면 "경쟁이 치열하고 LG가 없는 곳"과 "경쟁이 적고 LG가 조금 뒤진 곳"이 같은 숫자가 된다.

### `formulaVersion`

- 상세 점수 기반 좌표 매핑 버전은 `block-detail-market-lg-opportunity-v1`이다.
- 좌표가 하나라도 있는 미리보기와 새 저장 맵은 이 값을 반환·저장한다.
- 상세 조회는 저장 당시 좌표와 버전을 그대로 반환하고 **재계산하지 않는다.** 저장 이후 상세 점수가 재산출되어도 저장 맵의 좌표는 변하지 않는다.

### 좌표를 만들 수 없는 Block

`positioning_map_block.relative_x` / `relative_y`는 `NOT NULL`이다. 좌표가 없는 Block은 맵에 저장할 수 없다.

| 최신 상세 점수 | `coordinateStatus` | 미리보기 | 저장 |
|---|---|---|---|
| `market_score`와 `lg_opportunity_score` 모두 존재 | `READY` | 좌표 반환 | 허용 |
| 최신 스냅샷 없음 또는 두 점수 중 하나가 `NULL` | `UNAVAILABLE` | 좌표 `null` | 거부 |

미리보기는 좌표가 없는 Block도 `coordinateStatus`와 함께 돌려준다. 사용자가 "왜 이 Block은 지도에 없는가"를 알 수 있어야 하기 때문이다. 저장에서만 거부한다.

점수 `0`은 미산출이 아닌 측정값이므로 `0.000000` 좌표로 반환한다. 한 축만 존재하는 Block은 2차원 지도에 올릴 수 없으므로 두 좌표를 모두 `null`로 반환한다.

---

## 1. 포지셔닝 맵 미리보기 생성

### 1. API 설명

- **POST** `/api/positioning-maps/preview`
- 선택한 Block의 화면 표시 정보와 좌표를 반환한다. **이 요청은 아무것도 저장하지 않는다.**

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
| blockIds | `number[]` | 미리보기할 Block ID 목록. 중복 없이 2~10개. 배열 순서가 `displayOrder`가 된다 |

- mock data

  ```json
  {
    "blockIds": [101, 102]
  }
  ```

### 5. Response Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| blocks | `PositioningMapBlock[]` | 미리보기용 Block과 좌표 목록. 요청 순서를 유지한다 |
| blocks[].blockId | `number` | Block ID |
| blocks[].title | `string` | Block 제목 |
| blocks[].keywords | `string[]` | Block 키워드. 없으면 빈 배열 |
| blocks[].businessDivision | `string` | Block의 사업부 코드. 응답에 `relationType`은 내려가지 않는다 |
| blocks[].overallScore | `number \| null` | 최신 분석의 종합 점수. 미산출이면 `null` |
| blocks[].relativeX | `number \| null` | X축 좌표. `0`~`1`. 좌표가 없으면 `null` |
| blocks[].relativeY | `number \| null` | Y축 좌표. `0`~`1`. 좌표가 없으면 `null` |
| blocks[].coordinateStatus | `string` | 좌표 상태. 위 "좌표를 만들 수 없는 Block" 표 참고 |
| blocks[].displayOrder | `number` | 선택 순서. 0부터 시작 |
| formulaVersion | `string \| null` | 좌표 산식 버전. 좌표가 있는 Block이 하나도 없으면 `null` |
| placeableCount | `number` | 좌표를 가진 Block 수. 저장 가능 여부 판단에 쓴다 |

- mock data

  ```json
  {
    "success": true,
    "data": {
      "blocks": [
        {
          "blockId": 101,
          "title": "유아용품 살균건조기",
          "keywords": ["젯병", "장난감", "건조기"],
          "businessDivision": "LIVING_SOLUTION",
          "overallScore": 96.0,
          "relativeX": 0.2,
          "relativeY": 0.8,
          "coordinateStatus": "READY",
          "displayOrder": 0
        },
        {
          "blockId": 102,
          "title": "미디어월 숨김 수납",
          "keywords": ["수납", "미디어월"],
          "businessDivision": "LIVING_SOLUTION",
          "overallScore": null,
          "relativeX": null,
          "relativeY": null,
          "coordinateStatus": "UNAVAILABLE",
          "displayOrder": 1
        }
      ],
      "formulaVersion": "block-detail-market-lg-opportunity-v1",
      "placeableCount": 1
    }
  }
  ```

---

## 2. 포지셔닝 맵 저장

### 1. API 설명

- **POST** `/api/positioning-maps`
- 선택한 Block을 현재 사용자의 저장 맵으로 등록한다. 서버가 좌표를 스냅샷으로 함께 저장한다.
- 이름이 비어 있으면 서버가 기본명을 적용한다.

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
| name | `string \| null` | 맵 이름. 생략·`null`·공백뿐이면 기본명을 적용한다. 공백 제거 후 최대 100자 |
| blockIds | `number[]` | 저장할 Block ID 목록. 중복 없이 2~10개이며 배열 순서가 표시 순서가 된다 |

- mock data

  ```json
  {
    "name": "9월 신사업 후보",
    "blockIds": [101, 102]
  }
  ```

### 5. Response Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| id | `number` | 생성된 맵 ID |
| name | `string` | 적용된 맵 이름 |
| blockCount | `number` | 포함 Block 수 |
| createdAt | `string` | 생성 시각. ISO-8601 UTC |
| updatedAt | `string` | 수정 시각. ISO-8601 UTC |

- mock data

  ```json
  {
    "success": true,
    "data": {
      "id": 31,
      "name": "9월 신사업 후보",
      "blockCount": 2,
      "createdAt": "2026-09-14T03:30:00Z",
      "updatedAt": "2026-09-14T03:30:00Z"
    }
  }
  ```

### 기본명

`yyMMddHHmm 포지셔닝 맵` 형식이다. 예: `2609140330 포지셔닝 맵`.

**KST 기준으로 만든다.** 사용자에게 보이는 이름이므로 UTC를 쓰지 않는다. 응답의 `createdAt`이 UTC인 것과 별개다.

이름 중복은 허용한다. 같은 분에 두 번 저장하면 같은 기본명을 가진 맵이 두 개 생기며, 이는 오류가 아니다.

---

## 3. 저장한 포지셔닝 맵 목록 조회

### 1. API 설명

- **GET** `/api/positioning-maps`
- 현재 사용자가 저장한 맵을 최근 수정 순으로 조회한다. 페이지네이션을 두지 않는다.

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

### 5. Response Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| maps | `PositioningMapSummary[]` | 저장한 맵 목록. 없으면 빈 배열 |
| maps[].id | `number` | 맵 ID |
| maps[].name | `string` | 맵 이름 |
| maps[].blockCount | `number` | 포함 Block 수. `divisionCounts`의 합과 같다 |
| maps[].divisionCounts | `object` | 사업부별 포함 Block 수. 사업부 4종을 모두 포함하며 해당 Block이 없으면 `0`이다 |
| maps[].createdAt | `string` | 생성 시각. ISO-8601 UTC |
| maps[].updatedAt | `string` | 수정 시각. ISO-8601 UTC |

정렬은 `updatedAt` **내림차순**이며, 같은 시각은 `id` 내림차순으로 고정한다.

`divisionCounts`의 키는 `LIVING_SOLUTION`, `KITCHEN_SOLUTION`, `BUILTIN_COOKING`, `COMPONENT_SOLUTION` 네 개로 고정한다. 값이 `0`인 사업부를 응답에서 뺀다면 화면이 "포함된 Block이 없다"와 "서버가 알려 주지 않았다"를 구분할 수 없다. 사업부 값은 저장 당시가 아니라 Block의 **현재** `business_division`이다.

- mock data

  ```json
  {
    "success": true,
    "data": {
      "maps": [
        {
          "id": 31,
          "name": "9월 신사업 후보",
          "blockCount": 2,
          "divisionCounts": {
            "LIVING_SOLUTION": 1,
            "KITCHEN_SOLUTION": 1,
            "BUILTIN_COOKING": 0,
            "COMPONENT_SOLUTION": 0
          },
          "createdAt": "2026-09-14T03:30:00Z",
          "updatedAt": "2026-09-14T03:30:00Z"
        }
      ]
    }
  }
  ```

---

## 4. 저장한 포지셔닝 맵 상세 조회

### 1. API 설명

- **GET** `/api/positioning-maps/{mapId}`
- 현재 사용자가 소유한 저장 맵의 이름과 Block별 표시 정보를 조회한다.
- 좌표는 **저장 당시 값**이다. 재계산하지 않는다.

### 2. Query Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 3. Path Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| mapId | `number` | 조회할 포지셔닝 맵 ID |

### 4. Request Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 5. Response Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| id | `number` | 맵 ID |
| name | `string` | 맵 이름 |
| blocks | `PositioningMapBlock[]` | 저장 당시의 Block과 좌표 목록. `displayOrder` 오름차순 |
| blocks[].blockId | `number` | Block ID |
| blocks[].title | `string` | Block 제목. **현재 값**이다 |
| blocks[].keywords | `string[]` | Block 키워드. **현재 값**이다 |
| blocks[].businessDivision | `string` | Block의 사업부 코드. **현재 값**이다 |
| blocks[].overallScore | `number \| null` | 최신 분석의 종합 점수. **현재 값**이다 |
| blocks[].relativeX | `number` | X축 좌표. **저장 당시 값** |
| blocks[].relativeY | `number` | Y축 좌표. **저장 당시 값** |
| blocks[].displayOrder | `number` | 표시 순서. 0부터 시작 |
| formulaVersion | `string \| null` | 저장 당시 좌표 산식 버전 |
| createdAt | `string` | 생성 시각. ISO-8601 UTC |
| updatedAt | `string` | 수정 시각. ISO-8601 UTC |

**표시 정보와 좌표의 기준 시점이 다르다.** 제목·키워드·점수는 현재 Block 값을 보여 주고, 좌표만 저장 시점 스냅샷이다. 맵은 "그때 이렇게 배치했다"를 보존하지만 Block 자체의 최신 정보를 숨길 이유는 없기 때문이다.

상세 응답에 `coordinateStatus`를 두지 않는다. 저장된 Block은 정의상 좌표를 가진다.

- mock data

  ```json
  {
    "success": true,
    "data": {
      "id": 31,
      "name": "9월 신사업 후보",
      "blocks": [
        {
          "blockId": 101,
          "title": "유아용품 살균건조기",
          "keywords": ["젯병", "장난감", "건조기"],
          "businessDivision": "LIVING_SOLUTION",
          "overallScore": 96.0,
          "relativeX": 0.2,
          "relativeY": 0.8,
          "displayOrder": 0
        }
      ],
      "formulaVersion": "block-detail-market-lg-opportunity-v1",
      "createdAt": "2026-09-14T03:30:00Z",
      "updatedAt": "2026-09-14T03:30:00Z"
    }
  }
  ```

---

## 5. 포지셔닝 맵 이름 수정

### 1. API 설명

- **PATCH** `/api/positioning-maps/{mapId}`
- 현재 사용자가 소유한 저장 맵의 이름을 수정한다. Block 구성과 좌표는 바뀌지 않는다.

### 2. Query Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 3. Path Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| mapId | `number` | 이름을 수정할 포지셔닝 맵 ID |

### 4. Request Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| name | `string` | 변경할 이름. 공백만 허용하지 않으며 공백 제거 후 1~100자 |

저장과 달리 이름 생략을 허용하지 않는다. 이름을 바꾸는 요청이므로 기본명을 적용하지 않는다.

- mock data

  ```json
  {
    "name": "9월 신사업 검토 맵"
  }
  ```

### 5. Response Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| id | `number` | 맵 ID |
| name | `string` | 변경된 맵 이름 |
| updatedAt | `string` | 이름 수정 시각. ISO-8601 UTC |

- mock data

  ```json
  {
    "success": true,
    "data": {
      "id": 31,
      "name": "9월 신사업 검토 맵",
      "updatedAt": "2026-09-14T04:00:00Z"
    }
  }
  ```

---

## 6. 포지셔닝 맵 삭제

### 1. API 설명

- **DELETE** `/api/positioning-maps/{mapId}`
- 현재 사용자가 소유한 저장 맵과 해당 맵의 Block 배치 정보를 삭제한다.

### 2. Query Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 3. Path Params

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| mapId | `number` | 삭제할 포지셔닝 맵 ID |

### 4. Request Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 없음 |

### 5. Response Body

| 필드명 | 타입 | 설명 |
| --- | --- | --- |
| 없음 | 없음 | 삭제 성공 시 `data`를 포함하지 않음 |

`positioning_map_block` 행을 먼저 지우고 `positioning_map`을 지운다. ERD가 FK 삭제 cascade를 정의하지 않았으므로 애플리케이션이 순서를 보장한다.

삭제는 멱등하지 않다. 이미 없는 맵은 404다. 존재 여부를 노출하지 않기 위해 타인 맵도 같은 404를 반환한다.

- mock data

  ```json
  {
    "success": true
  }
  ```

---

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `relativeX` | 경쟁사 시장 활동성. 클수록 경쟁사가 활발한 영역이다 |
| `relativeY` | LG 상대 결핍. 클수록 경쟁사 대비 LG 활동이 적다 |
| `relativeY = 0` | LG가 경쟁사 평균 이상이거나, **경쟁사 기준값이 0이어서 비교 대상이 없다.** 후자는 화이트스페이스가 아니라 "경쟁사도 하지 않는 영역"이다 |
| `relativeX`/`relativeY = null` | 미리보기에서만 나타난다. 좌표 미산출이며 0이 아니다. 이유는 `coordinateStatus`가 구분한다 |
| `coordinateStatus = READY_PARTIAL_BASIS` | 측정한 지표만으로 산출한 좌표다. 세 지표 전부가 아니다 |
| `coordinateStatus = LOW_ACTIVITY` | 현재 질의 기준 관측이 적다. 시장 부재의 증거가 아니다 |
| `overallScore` | 5축 조사 우선순위. **좌표와 무관하다.** 버블 크기·정렬 보조값으로만 쓴다 |
| `formulaVersion` | 좌표 산식 버전. 값이 다른 좌표를 같은 지도에 함께 그리지 않는다 |
| `displayOrder` | 사용자가 고른 순서. 0부터 시작하며 좌표와 무관하다 |
| `blockCount` | 맵에 포함된 Block 수. 항상 2~10이다 |
| `maps = []` | 저장한 맵이 없음. 오류가 아니다 |

## 스키마 변경

이 기능은 Flyway 마이그레이션 1건을 포함한다. `persistence-erd.md`를 같은 PR에서 갱신한다.

| 테이블 | 컬럼 | 정의 |
|---|---|---|
| `positioning_map` | `coordinate_formula_version` | `VARCHAR(100)` NULL. 저장 당시 좌표 산식 버전 |

이 컬럼이 없으면 저장 맵의 좌표가 어느 산식에서 나왔는지 알 수 없다. 3C는 질의·비교군·정규화 상한이 바뀔 때마다 버전을 올리고 이전 좌표와 같은 지도에서 비교하지 않으므로, 버전을 남기지 않은 스냅샷은 재현도 검증도 되지 않는다.

기존 행이 없으므로 `NULL` 허용으로 추가한다.

좌표 원본을 담는 3C 결과 테이블은 이 기능의 범위가 아니다. 테이블·컬럼 이름과 적재 계약은 Issue #29에서 확정하며, 그때까지 이 문서는 필드 의미(`market_activity_x`, `lg_deficit_y`, `status`, `formula_version`)로만 참조한다.

## 예외 처리

| 상황 | 동작 |
|---|---|
| 저장한 맵이 없음 | 200. `maps: []` |
| 미리보기에 좌표 없는 Block 포함 | 200. 해당 Block의 좌표는 `null`, `coordinateStatus`로 사유 전달 |
| 저장 요청에 좌표 없는 Block 포함 | 400 `POSITIONING_MAP_003`. **맵을 만들지 않는다** |
| `blockIds`가 2개 미만 또는 10개 초과 | 400 `POSITIONING_MAP_002` |
| `blockIds`에 중복 ID 포함 | 400 `POSITIONING_MAP_002` |
| 존재하지 않는 `blockId` 포함 | 404 `BLOCK_001`. 맵을 만들지 않는다 |
| `name`이 공백 제거 후 100자 초과 | 400 `COMMON_001` |
| 이름 수정 요청의 `name`이 공백뿐이거나 없음 | 400 `COMMON_001` |
| 존재하지 않는 `mapId` | 404 `POSITIONING_MAP_001` |
| 타인 소유 맵 접근 | 404 `POSITIONING_MAP_001`. 403을 쓰지 않는다 |
| 인증 토큰이 없거나 유효하지 않음 | 401 `AUTH_002` |

저장과 미리보기는 **전부 성공하거나 전부 실패한다.** 일부 Block만 저장하지 않는다. 사용자가 고른 조합이 곧 맵이므로 서버가 임의로 일부를 빼면 다른 맵이 된다.

타인 소유 맵에 403을 쓰지 않는 이유가 있다. 403은 "그 맵은 있고 네 것이 아니다"를 알려 준다. 맵 ID를 훑어 다른 사용자의 저장 개수를 추정할 수 있으므로 404로 통일한다.

### 오류 응답

| HTTP 상태 | 코드 | 조건 |
| --- | --- | --- |
| 400 | `COMMON_001` | `name` 길이 위반 등 요청 값이 유효하지 않음 |
| 400 | `POSITIONING_MAP_002` | `blockIds` 개수 또는 중복 규칙 위반 |
| 400 | `POSITIONING_MAP_003` | 좌표를 산출할 수 없는 Block이 포함됨 |
| 401 | `AUTH_002` | 인증이 필요하거나 토큰이 유효하지 않음 |
| 404 | `BLOCK_001` | 요청한 블록이 존재하지 않음 |
| 404 | `POSITIONING_MAP_001` | 요청한 맵이 존재하지 않거나 소유자가 아님 |

`POSITIONING_MAP_003`의 `detail`에는 거부된 `blockId`와 `coordinateStatus`를 담는다. 내부 예외 메시지는 담지 않는다.

## Acceptance Criteria

- [ ] `relativeX`/`relativeY`가 3C `market_activity_x`/`lg_deficit_y`를 100으로 나눈 값과 일치한다.
- [ ] 같은 Block을 다른 조합으로 미리보기해도 좌표가 변하지 않는다.
- [ ] 5축 점수와 `overallScore`가 좌표 계산에 사용되지 않는다.
- [ ] X와 Y를 곱한 단일 순위 점수가 생성되지 않는다.
- [ ] 좌표 없는 Block이 미리보기에 `coordinateStatus`와 `null` 좌표로 포함된다.
- [ ] 좌표 없는 Block이 포함된 저장 요청이 400 `POSITIONING_MAP_003`으로 거부되고 맵이 생성되지 않는다.
- [ ] `blockIds`가 2개 미만, 10개 초과, 중복 포함일 때 400 `POSITIONING_MAP_002`로 거부된다.
- [ ] 존재하지 않는 `blockId`가 포함되면 404 `BLOCK_001`이며 맵이 생성되지 않는다.
- [ ] 미리보기 요청이 어떤 행도 생성하지 않는다.
- [ ] `blockIds` 배열 순서가 `displayOrder` 0부터의 값으로 저장된다.
- [ ] 저장 맵이 `coordinate_formula_version`을 기록하고, 이후 3C 재산출이 저장 좌표를 바꾸지 않는다.
- [ ] `name`이 없거나 공백뿐이면 KST 기준 `yyMMddHHmm 포지셔닝 맵` 기본명이 적용된다.
- [ ] 이름 수정에서 공백뿐인 `name`이 400으로 거부된다.
- [ ] 좌표가 `0.000000`~`1.000000` 범위로 저장되고 DB CHECK를 위반하지 않는다.
- [ ] 목록 조회가 `updatedAt` 내림차순, 같은 시각은 `id` 내림차순으로 정렬된다.
- [ ] 목록 조회가 본인 맵만 반환한다.
- [ ] 타인 맵의 조회·수정·삭제가 404 `POSITIONING_MAP_001`을 반환한다.
- [ ] 삭제 후 `positioning_map_block` 행이 남지 않는다.
- [ ] 삭제 응답이 `data` 없이 `success: true`만 포함한다.
- [ ] 이름 수정 응답의 `updatedAt`이 실제 수정 시각으로 갱신된다.
- [ ] 인증 없이 호출하면 401 `AUTH_002`를 반환한다.
- [ ] 모든 시각이 ISO-8601 UTC 문자열이다.
- [ ] 위 항목이 Python 파이프라인·외부 API·유료 AI 호출 없이 DB fixture로 검증된다.

## 관련 Decision

- `docs/decisions/001-python-collection-analysis-ownership.md`
- `docs/decisions/004-jwt-authentication.md`
- PALGAM-AI `docs/specs/competitive-positioning.md` (좌표 산식 정본)
- PALGAM-AI `docs/decisions/002-competitive-positioning-axes.md`
