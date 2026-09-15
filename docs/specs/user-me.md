# 내 정보 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

로그인한 사용자가 본인의 이름/이메일/소속 사업부를 조회한다. userId를 요청 파라미터로 받지 않고, `Authorization: Bearer <accessToken>`으로 인증된 사용자 본인 정보만 반환한다 (`docs/specs/auth-login.md` 선행).

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/users/me` 요청
2. 서버가 accessToken의 subject(userId)로 `users`를 조회
3. 이름/이메일/소속 사업부를 응답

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

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data.email` | 없으면 `null` |
| `data.businessDivision` | 소속 사업부 코드. 없으면 `null` (미배정 상태) |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| accessToken은 유효하나 User가 DB에 없음 | 404, `COMMON_004`. accessToken 발급 이후(만료 전 30분 이내) 계정이 삭제된 드문 경우 |

## Acceptance Criteria

- [ ] 유효한 accessToken으로 요청 시 이름/이메일/소속사업부를 정상 반환한다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다
- [ ] accessToken은 유효하나 User가 없으면 404를 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
