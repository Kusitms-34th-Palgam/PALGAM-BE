# 004. 인증 방식으로 JWT 채택

- **상태**: 승인
- **날짜**: 2026-09-15
- **관련**: `docs/specs/auth-login.md`, GROUND_RULES.md 4절/5-1절

## 배경

로그인/로그아웃 기능 도입에 앞서 인증 방식을 정해야 한다. Spring Session 등 서버 세션 저장 방식과 JWT(stateless 토큰) 중 선택이 필요하다.

로그아웃 시 refreshToken을 즉시 무효화(revoke)할 수 있어야 한다. 순수 stateless JWT는 서버에 아무것도 저장하지 않는 대신, 로그아웃하거나 탈취된 토큰도 만료 전까지 계속 유효하다는 단점이 있다.

## 결정

- 인증 방식은 JWT로 확정한다 — accessToken은 JWT, refreshToken은 서버가 발급하는 opaque 값이다 (아래).
- Spring Security를 도입하고, `AuthenticationEntryPoint`/`AccessDeniedHandler`를 별도 구현해 `ApiResponse` 형식으로 인증/인가 실패를 응답한다 (`GlobalExceptionHandler`를 타지 않음).
- refreshToken은 서버에 저장해 로그아웃 시 즉시 무효화한다. 별도 Redis 없이 기존 Postgres에 `refresh_tokens` 테이블을 추가한다(이미 DB가 있고, 이 프로젝트 규모에 별도 인프라를 늘릴 이유가 없음).
- 저장 시 토큰 원문이 아니라 해시를 저장한다(비밀번호와 동일 원칙). DB 유출 시에도 토큰을 바로 재사용할 수 없게 한다.
- 만료 시간: accessToken 30분. refreshToken은 `autoLogin`에 따라 다르다(아래).
- `autoLogin`은 refreshToken 발급 여부가 아니라 **refreshToken의 만료 시간**을 바꾼다: `false`(기본) 1일, `true` 14일.
- `POST /api/auth/refresh`로 accessToken을 재발급한다. refreshToken 자체는 로테이션하지 않는다(구현 단순화, 필요 시 향후 강화). refreshToken이 이 결정의 실효성을 가지려면 이 엔드포인트가 반드시 있어야 한다 — 없으면 `autoLogin`/만료 시간 설정이 전부 무의미해짐.
- 로그인 실패 횟수 제한/계정 잠금은 이번 범위에 없음(명시적으로 미도입, 필요 시 별도 이슈).

## 검토한 대안

| 대안 | 장점 | 단점 | 선택하지 않은 이유 |
|---|---|---|---|
| 서버 세션(Spring Session) | 즉시 무효화 용이, 구현 단순 | 세션 저장소 필요, 수평 확장 시 세션 공유 필요 | 별도 인프라(Redis 등) 도입 비용 대비 이 프로젝트 규모에 과함 |
| 순수 stateless JWT (저장 안 함) | 인프라 추가 없음, 구현 단순 | 로그아웃해도 만료 전까지 토큰이 유효함 | 로그아웃이 이름값을 못함 — 보안상 받아들이기 어려움 |
| JWT + refreshToken DB 저장 (선택) | 즉시 무효화 가능, 기존 Postgres만으로 구현 | accessToken 자체는 만료 전까지 무효화 불가(30분 창은 감수) | - |

## 트레이드오프

accessToken은 짧은 만료(30분) 동안은 저장 없이 검증하므로, 그 창 안에서는 즉시 무효화가 안 된다. refreshToken은 DB 저장으로 즉시 무효화되지만, 매 재발급 요청마다 DB 조회가 한 번 더 든다.

## 되돌리는 비용

중간. 서버 세션 방식으로 전환하려면 클라이언트의 토큰 저장/전송 로직, `SecurityConfig`의 인증 필터 체인, `refresh_tokens` 테이블과 세션 저장소 구성을 다시 설계해야 한다.
