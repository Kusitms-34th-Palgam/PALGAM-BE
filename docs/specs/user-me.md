# 내 정보 조회/변경

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

로그인한 사용자가 본인의 이름/이메일/소속 사업부를 조회하고, 소속 사업부를 변경한다. userId를 요청 파라미터로 받지 않고, `Authorization: Bearer <accessToken>`으로 인증된 사용자 본인만 대상으로 한다 (`docs/specs/auth-login.md` 선행). 다른 사용자의 정보를 지정할 방법은 없다.

## 동작

**조회**

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/users/me` 요청
2. 서버가 accessToken의 subject(userId)로 `users`를 조회
3. 이름/이메일/소속 사업부를 응답

**변경**

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `PATCH /api/users/me/department`로 새 `businessDivision` 요청
2. 서버가 accessToken의 subject(userId)로 `users`를 조회해 `business_division`을 변경
3. 변경된 값을 응답

## API 계약

### `GET /api/users/me`

**요청**

Header: `Authorization: Bearer <accessToken>`

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "id": 1,
    "lgUserId": "dohyeon.park",
    "name": "박도현",
    "email": "dohyeon.park@lg.com",
    "businessDivision": "LIVING_SOLUTION"
  }
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공 |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |
| 404 | accessToken은 유효하나 해당 유저가 더 이상 존재하지 않음 (`COMMON_004`) |

### `PATCH /api/users/me/department`

**요청**

Header: `Authorization: Bearer <accessToken>`

```json
{
  "businessDivision": "LIVING_SOLUTION"
}
```

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "businessDivision": "LIVING_SOLUTION"
  }
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 변경 성공 |
| 400 | `businessDivision` 누락 (`COMMON_001`) 또는 정의된 코드가 아님 (`COMMON_002`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |
| 404 | accessToken은 유효하나 해당 유저가 더 이상 존재하지 않음 (`COMMON_004`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data.email` | 없으면 `null` |
| `data.businessDivision` | 소속 사업부 코드. 없으면 `null` (미배정 상태). `LIVING_SOLUTION`/`KITCHEN_SOLUTION`/`BUILTIN_COOKING`/`COMPONENT_SOLUTION` 네 코드로 고정된다 — Java `BusinessDivision` enum과 DB CHECK 제약으로 강제 (`docs/specs/persistence-erd.md`의 `BusinessDivision` 계약 참고) |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| accessToken은 유효하나 User가 DB에 없음 | 404, `COMMON_004`. accessToken 발급 이후(만료 전 30분 이내) 계정이 삭제된 드문 경우 |
| `businessDivision` 누락 | 400, `COMMON_001` |
| `businessDivision`이 정의된 4개 코드에 없음 | 400, `COMMON_002` (JSON 역직렬화 단계에서 거부) |

## Acceptance Criteria

- [ ] 유효한 accessToken으로 요청 시 이름/이메일/소속사업부를 정상 반환한다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다
- [ ] accessToken은 유효하나 User가 없으면 404를 반환한다
- [ ] 유효한 accessToken + `businessDivision`으로 변경 요청 시 변경된 값을 반환한다
- [ ] 토큰 없이 변경 요청 시 401을 반환한다
- [ ] `businessDivision`이 없으면 400을 반환한다
- [ ] `businessDivision`이 정의된 코드가 아니면 400을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
