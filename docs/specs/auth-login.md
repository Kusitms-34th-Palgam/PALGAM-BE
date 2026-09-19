# 로그인/로그아웃

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

`lgUserId`(사번)와 비밀번호로 로그인해 accessToken(JWT)과 refreshToken(서버가 발급하는 opaque 값)을 발급받는다. 이후 요청은 `Authorization: Bearer <accessToken>`으로 인증한다.

## 동작

1. 사용자가 `lgUserId` + `password`로 로그인 요청
2. 서버가 `users.password_hash`와 대조해 자격 검증
3. 성공 시 accessToken(30분) + refreshToken(1일 또는 14일, `autoLogin` 기준) 발급, 사용자 정보 함께 반환. refreshToken은 해시로 `refresh_tokens` 테이블에 저장
4. 이후 요청은 accessToken으로 인증. accessToken 만료 시 클라이언트는 refreshToken으로 `POST /api/auth/refresh`를 호출해 새 accessToken을 받는다 (재로그인 없이)
5. 로그아웃 시 저장된 refreshToken을 revoke 처리(삭제 또는 revoked 표시)한다. 이후 그 refreshToken으로 `/api/auth/refresh`를 호출해도 거부된다

## 비즈니스 규칙

- 로그인 실패 횟수 제한/계정 잠금: **없음** (이번 범위에 미도입, 필요 시 별도 이슈)
- 로그아웃 시 refreshToken은 서버에 저장된 해시를 revoke해 즉시 무효화한다. accessToken 자체는 무효화하지 않으며 만료(30분) 전까지는 유효하다 — 상세 근거는 ADR(004) 참고
- accessToken 만료: 30분
- refreshToken 만료: `autoLogin=false`(기본) 1일, `autoLogin=true` 14일
- `autoLogin`은 refreshToken 발급 여부에는 영향을 주지 않는다. refreshToken의 만료 시간만 바꾼다.

## API 계약

### 공통 CORS 정책

- 프론트엔드 연동을 위해 모든 경로에서 모든 origin, HTTP 메서드, 요청 헤더를 허용한다.
- CORS 사전 요청(OPTIONS)은 인증 없이 처리하며, 실제 요청의 기존 JWT 인증 규칙은 유지한다.
- 인증은 명시적인 `Authorization: Bearer <accessToken>` 헤더를 사용한다. 쿠키 등 브라우저 credentials 포함 모드는 허용하지 않는다.
- 현재 전체 origin 허용은 임시 정책이며, 추후 프론트엔드 도메인 확정 시 제한한다.

### `POST /api/auth/login`

**요청**

```json
{
  "lgUserId": "dohyeon.park",
  "password": "P@ssw0rd!",
  "autoLogin": true
}
```

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9...",
    "refreshToken": "Qm5oteh0xDFz8zxX5yaXQNUG7cvnRPEuZ7FWXq6TYQqR",
    "user": {
      "id": 1,
      "lgUserId": "dohyeon.park",
      "name": "박도현",
      "businessDivision": "LIVING_SOLUTION"
    }
  }
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 인증 성공 |
| 400 | `lgUserId`/`password` 누락 등 입력 오류 |
| 401 | `lgUserId` 없음 또는 비밀번호 불일치 (`AUTH_001`) |

### `POST /api/auth/refresh`

**요청**

```json
{
  "refreshToken": "Qm5oteh0xDFz8zxX5yaXQNUG7cvnRPEuZ7FWXq6TYQqR"
}
```

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "accessToken": "eyJhbGciOiJIUzI1NiJ9..."
  }
}
```

refreshToken은 로테이션하지 않는다(같은 값 그대로 유지, 만료 전까지 재사용 가능).

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 새 accessToken 발급 성공 |
| 401 | refreshToken 없음/만료/revoked (`AUTH_004`) |

### `POST /api/auth/logout`

**요청**

Header: `Authorization: Bearer <accessToken>`

```json
{}
```

**응답 (200)**

```json
{ "success": true, "data": null }
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 로그아웃 처리 완료 |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `lgUserId` | MY LG ID 로그인 아이디(사번). `users.lg_user_id`와 매핑, UNIQUE |
| `password` (요청) | 평문 전송, 서버에서 즉시 해시 비교 후 폐기. 로그에 남기지 않는다 |
| `password_hash` (저장) | bcrypt 등으로 해시된 값. 평문 저장 안 함 |
| `autoLogin` | refreshToken 만료 시간을 늘릴지 여부. `false` 1일 / `true` 14일 |
| `data.accessToken` | 요청 인증용 단기 토큰, 30분 만료 |
| `data.refreshToken` | accessToken 재발급용 토큰. 해시로 `refresh_tokens`에 저장, 로그아웃 시 revoke |
| `data.user.businessDivision` | 소속 사업부 코드. 없으면 `null` (미배정 상태) |

## 예외 처리

| 상황 | 동작 |
|---|---|
| `lgUserId` 존재하지 않음 | 401, `AUTH_001` (비밀번호 불일치와 동일 메시지 — 계정 존재 여부 노출 방지) |
| 비밀번호 불일치 | 401, `AUTH_001` |
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| 권한 부족(인가 실패) | 403, `AUTH_003`, `AccessDeniedHandler`가 `ApiResponse` 형식으로 응답 |
| refreshToken 없음/만료/revoked | 401, `AUTH_004` |
| 인증 실패 시 로그 | WARN, 스택트레이스 없음 (`GROUND_RULES.md` 5-1절 기준) |

## Acceptance Criteria

- [ ] 임의의 origin에서 요청한 CORS 사전 요청이 인증 없이 성공하고 요청 메서드·헤더를 허용한다
- [ ] 교차 출처 실제 요청은 CORS 헤더를 반환하면서 기존 JWT 인증을 유지한다 (미인증 401, 인증 성공 시 정상 응답)
- [ ] 인증 필요 API가 미인증 요청에 `ApiResponse` 형식으로 401을 반환한다
- [ ] 권한 부족 시 동일 형식으로 403을 반환한다
- [ ] 인증된 요청 로그에 `memberId`가 남고, 미인증 요청은 게스트로 구분된다
- [ ] 요청 종료 후 MDC에 값이 남지 않는다 (스레드 재사용 확인)
- [ ] 유효한 refreshToken으로 `/api/auth/refresh` 호출 시 새 accessToken을 받는다
- [ ] 로그아웃(revoked)된 refreshToken으로 `/api/auth/refresh` 호출 시 401을 반환한다
- [ ] 외부 인증 서버 호출 없이 CI가 통과한다
- [ ] ADR(004) 작성 완료

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
