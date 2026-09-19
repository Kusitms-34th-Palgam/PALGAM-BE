# 메가트렌드 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

고정된 메가트렌드 목록(8개)을 조회한다. 필터·홈 화면 등에서 선택지로 쓰인다. `mega_trend`는 Flyway 시드로 고정된 닫힌 목록이며(`docs/specs/persistence-erd.md` 136~147행), Python 파이프라인이 Block을 분류할 때도 이 목록만 참조한다.

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/megatrend` 요청
2. 서버가 `mega_trend` 전체를 `sort_order` 순으로 조회해 반환

## API 계약

### `GET /api/megatrend`

**요청**

Header: `Authorization: Bearer <accessToken>`

**응답 (200)**

```json
{
  "success": true,
  "data": [
    { "id": 1, "name": "1인 가구" },
    { "id": 2, "name": "펫" },
    { "id": 3, "name": "건강·웰니스" },
    { "id": 4, "name": "시니어·에이징" },
    { "id": 5, "name": "소형 주거·공간 효율" },
    { "id": 6, "name": "친환경·지속가능성" },
    { "id": 7, "name": "스마트홈·자동화" },
    { "id": 8, "name": "프리미엄 케어" }
  ]
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공 |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data[].id` | `mega_trend.id`. Block-MegaTrend 연결(`block_mega_trend.mega_trend_id`)과 동일한 값 |
| `data[].name` | 사용자에게 보여줄 한글 표시명. `code`(영문 상수, 예: `SINGLE_PERSON`)는 이 응답에 포함하지 않는다 — 클라이언트가 직접 쓸 일이 없다 |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |

## Acceptance Criteria

- [ ] 요청 시 메가트렌드 8개를 `sort_order` 순서대로 반환한다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
