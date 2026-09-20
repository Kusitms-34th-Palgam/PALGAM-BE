# 카테고리별 급상승 추이 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

대시보드 "누적추이" 위젯용. 최근 4주(주간) 또는 최근 7일(일간) 동안 소속 사업부(`BusinessDivision`: `LIVING_SOLUTION`/`KITCHEN_SOLUTION`/`BUILTIN_COOKING`/`COMPONENT_SOLUTION`)별로 신규 급상승 시드(Block)가 며칠/몇 주에 몇 개씩 생겼는지 반환한다.

> 처음에는 연관성 유형(`RelationType`)별로 집계했으나(#45), 실제 API 명세 확정 결과 사업부 기준이 맞는 것으로 확인되어 변경했다(#55). `Block.businessDivision`은 NOT NULL이라 `relationType`과 달리 미분류 Block이 없다 — 모든 Block이 어딘가에는 집계된다.

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/dashboard/trends`(옵션: `period`) 요청
2. `period=WEEKLY`(기본값)면 이번 주를 포함한 최근 4주, `period=DAILY`면 오늘을 포함한 최근 7일 구간을 만든다
3. 각 구간에 생성된 Block을 `businessDivision`별로 세어 반환한다

## API 계약

### `GET /api/dashboard/trends`

**요청**

Header: `Authorization: Bearer <accessToken>`

| 파라미터 | 필수 | 설명 |
|---|---|---|
| `period` | 아니오 | `WEEKLY`(기본값) 또는 `DAILY` |

**응답 (200, WEEKLY)**

```json
{
  "success": true,
  "data": {
    "items": [
      { "period": "8월 1째주", "categories": [
          { "businessDivision": "LIVING_SOLUTION", "count": 12 },
          { "businessDivision": "KITCHEN_SOLUTION", "count": 8 },
          { "businessDivision": "BUILTIN_COOKING", "count": 5 },
          { "businessDivision": "COMPONENT_SOLUTION", "count": 6 }
      ]},
      { "period": "8월 2째주", "categories": [ ... ] },
      { "period": "8월 3째주", "categories": [ ... ] },
      { "period": "8월 4째주", "categories": [ ... ] }
    ]
  }
}
```

`items`는 오래된 구간부터 최신 구간 순으로 4개(WEEKLY) 또는 7개(DAILY)다. `categories`는 항상 4개 `BusinessDivision`을 전부 포함하며, 그 기간에 없던 사업부는 `count: 0`이다.

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공 |
| 400 | `period`가 `WEEKLY`/`DAILY`가 아님 (`COMMON_001`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data.items[].period` | 구간 표시명. WEEKLY는 `"{월}월 {n}째주"`(그 주의 월요일이 속한 달의 몇 번째 주인지 — 그 달 1~7일이 1째주, 8~14일이 2째주...), DAILY는 `"{월}월 {일}일"` — 요청 파라미터 `period`(WEEKLY/DAILY 구분)와 이름은 같지만 다른 값이다, 혼동 주의 |
| `data.items[].categories[].count` | 그 구간(`[구간 시작, 구간 끝)`) 안에 **생성된**(Block.created_at 기준) 그 사업부의 Block 수 |
| 시간대 | 구간 경계는 KST(Asia/Seoul) 기준 하루/한 주다 — DB는 UTC로 저장하지만 "오늘"/"이번 주"는 한국 사용자 기준으로 판단한다 |
| 주 시작 | 월요일(ISO-8601). 예: 9월 1일이 화요일이면 그 주는 8월 31일(월)에 시작해 그 주 라벨은 "8월 5째주"가 아니라 그 주의 월요일이 속한 달·주차를 그대로 쓴다(월 경계를 넘는 주도 있음 — 라벨의 월은 항상 그 주의 월요일 기준) |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| `period` 값이 `WEEKLY`/`DAILY`가 아님 | 400, `COMMON_001` |

## Acceptance Criteria

- [ ] `period=WEEKLY` 요청 시 최근 4주 데이터가 주 단위로, 오래된 것부터 반환된다
- [ ] `period=DAILY` 요청 시 최근 7일 데이터가 일 단위로, 오래된 것부터 반환된다
- [ ] `period` 생략 시 `WEEKLY`로 동작한다
- [ ] 각 구간의 `categories`에 4개 `BusinessDivision`이 모두 포함된다(값 없으면 `count: 0`)
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
