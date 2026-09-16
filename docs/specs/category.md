# 사업부 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

선택 가능한 사업부 목록을 조회한다. `docs/specs/user-me.md`의 `PATCH /api/users/me/department`에 넣을 수 있는 값을 클라이언트가 미리 확인하는 용도다.

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/categories` 요청
2. 서버가 `BusinessDivision` enum에 정의된 값을 정의 순서 그대로 반환

## API 계약

### `GET /api/categories`

**요청**

Header: `Authorization: Bearer <accessToken>`

**응답 (200)**

```json
{
  "success": true,
  "data": ["LIVING_SOLUTION", "KITCHEN_SOLUTION", "BUILTIN_COOKING", "COMPONENT_SOLUTION"]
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
| `data[]` | `BusinessDivision` enum 상수명 그대로. `PATCH /api/users/me/department`의 `businessDivision` 요청 값으로 그대로 쓸 수 있다 (`docs/specs/persistence-erd.md`의 `BusinessDivision` 계약 참고) |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |

## Acceptance Criteria

- [ ] 요청 시 `BusinessDivision` enum 정의 순서와 값이 일치하는 배열을 반환한다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
