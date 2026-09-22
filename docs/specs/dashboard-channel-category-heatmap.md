# 카테고리×채널 히트맵 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

대시보드 히트맵 위젯용. 어떤 채널에서 어떤 메가트렌드 신호가 몰리는지 메가트렌드×채널 교차 집계를 보여준다. 행은 연결된 Block이 가장 많은 MegaTrend 상위 5개, 열은 최신 상세 스냅샷의 고객 근거(`BlockCustomerEvidence`)가 가장 많은 Channel 상위 6개다. 기간 필터는 없다 — 전체 기간 누적(`docs/specs/persistence-erd.md` 17~19행의 히트맵 집계 규칙을 그대로 따른다).

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/dashboard/channel-category-heatmap` 요청
2. 서버가 `BlockMegaTrend`로 연결된 distinct Block 수(채널 무관 전체 집계) 기준 MegaTrend 상위 5개를 행 후보로 선정
3. 최신 `BlockDetailSnapshot`에 `BlockCustomerEvidence`가 하나 이상 있는 distinct Block 수(메가트렌드 무관 전체 집계) 기준 Channel 상위 6개를 열 후보로 선정
4. 각 셀(행×열)은 해당 MegaTrend에 연결되고 최신 `BlockDetailSnapshot`에서 해당 Channel에 고객 근거가 있는 distinct Block 수
5. `rowTotal`/`columnTotals[].total`은 그 행/열에 표시되는 **셀 값들의 합**이다(2/3번의 전체 집계값이 아니다). 이 합산값 기준으로 행/열을 내림차순 정렬해 최종 순서를 정한다

## API 계약

### `GET /api/dashboard/channel-category-heatmap`

**요청**

Header: `Authorization: Bearer <accessToken>`

Query/Path Params, Request Body 없음.

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "rows": [
      {
        "megaTrend": "1인 가구",
        "cells": [
          { "channel": "인스타그램", "count": 20 },
          { "channel": "네이버 블로그", "count": 15 }
        ],
        "rowTotal": 35
      }
    ],
    "columnTotals": [
      { "channel": "인스타그램", "total": 55 },
      { "channel": "네이버 블로그", "total": 40 }
    ]
  }
}
```

`rows[].cells`는 `columnTotals`와 같은 순서, 같은 개수다 — `cells[i]`는 항상 `columnTotals[i]`에 대응한다. MegaTrend/Channel은 이름(`megaTrend`/`channel`)으로 식별하며 id는 응답에 포함하지 않는다. 연결된 Block/근거가 하나도 없는 MegaTrend/Channel은 애초에 상위 후보에서 빠진다(0으로 채워서 보여주지 않는다).

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공(데이터가 전혀 없으면 `rows: []`, `columnTotals: []`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data.rows[].rowTotal` | 그 행에 표시되는 `cells[].count` 값들의 **합**(6개 채널 셀 전부 더한 값) |
| `data.columnTotals[].total` | 그 열에 표시되는 `cells[].count` 값들의 **합**(5개 메가트렌드 행 전부 더한 값) |
| `data.rows[].cells[].count` | 그 MegaTrend에 연결되고 **그 Channel에도** 최신 상세 스냅샷 고객 근거가 있는 distinct Block 수 |
| "상위 5개/6개" **선정** | MegaTrend/Channel 각각 채널·메가트렌드 무관 전체 distinct Block 수 내림차순으로 후보를 고른다. 동률이면 별도 기준 없이 DB가 정한 순서를 그대로 쓴다. 상위 밖 항목은 아예 표시하지 않는다 |
| 응답의 행/열 **정렬** | 위에서 계산한 `rowTotal`/`columnTotals[].total`(셀 합산값) 내림차순 — 선정 기준(전체 집계)과 다를 수 있다 |
| 집계 기간 | 전체 기간 누적. 최근 N주 같은 기간 제한 없음 |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |

## Acceptance Criteria

- [ ] 메가트렌드 상위 5개, 채널 상위 6개가 각각의 전체 총계(연결/근거 Block 수) 내림차순으로 정확히 선정된다
- [ ] 셀 값이 해당 행·열 조합의 distinct Block 수 기준으로 정확히 집계된다
- [ ] 한 Block이 같은 행 안에서 여러 채널 셀에 중복 집계될 수 있다(같은 채널 안에서는 distinct 유지)
- [ ] `rowTotal`/`columnTotals[].total`이 표시되는 셀 값들의 합으로 정확히 계산되고, 그 값 기준으로 최종 정렬된다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
