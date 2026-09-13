# PALGAM-BE

Spring Boot 백엔드.

## 요구 환경

- JDK 21
- PostgreSQL 16+
- Docker (Testcontainers 기반 테스트 실행 시)

## 로컬 실행

```sh
# 환경변수 준비 (.env는 커밋하지 않는다)
cp .env.example .env

export $(grep -v '^#' .env | xargs)

./gradlew bootRun
```

## 검증

```sh
./gradlew build     # 컴파일 + 테스트
./gradlew test      # 테스트만
```

필수 CI는 Python 수집·분석·트렌드 파이프라인, 외부 API, 유료 AI 호출 없이 통과해야 한다.
Spring의 파이프라인 산출물 조회는 DB fixture 기반 테스트로 검증한다.

## 문서

| 문서 | 내용 |
|---|---|
| [`docs/PRD.md`](docs/PRD.md) | 제품 목표, 사용자, 범위 |
| [`docs/GROUND_RULES.md`](docs/GROUND_RULES.md) | 팀 공통 개발 원칙 |
| [`docs/specs/`](docs/specs) | 기능별 동작과 완료 조건 |
| [`docs/decisions/`](docs/decisions) | 기술적 의사결정과 근거 |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | 브랜치, 이슈, 커밋, PR 절차 |
| [`AGENTS.md`](AGENTS.md) | AI 개발 도구 작업 규칙 |

## 패키지 구조

최상위는 계층, 그 아래를 도메인으로 나눈다.

```
com.palgam
├── api/            컨트롤러 + 요청/응답 DTO
│   ├── collection/
│   ├── analysis/
│   └── trend/
├── application/    서비스 + 유스케이스 실행
│   ├── collection/
│   ├── analysis/
│   └── trend/
├── domain/         엔티티 + Repository + 도메인 규칙
│   ├── collection/
│   ├── analysis/
│   └── trend/
└── global/
    ├── common/     ApiResponse
    ├── error/      ErrorCode, BusinessException, GlobalExceptionHandler
    ├── logging/    LoggingUtil, MdcLoggingFilter
    └── config/
```

import 방향은 `api → application → domain` 한 방향이다.
수집·분석·트렌드 산출과 외부 API·AI 호출은 Python 파이프라인이 담당하고 DB에 저장한다. Java 애플리케이션은 파이프라인 산출물을 조회한다.
경계 규칙은 [`docs/GROUND_RULES.md`](docs/GROUND_RULES.md) 5절 참조.

## 응답 형식

```json
{ "success": true,  "data": { } }
{ "success": false, "error": { "code": "COMMON_001", "message": "...", "detail": { } } }
```

에러 코드는 `global/error/ErrorCode`에만 정의한다.
예상하지 못한 오류는 `error.detail.eventId`를 내려주며, 같은 값이 서버 로그에 남는다.
상세는 [`docs/GROUND_RULES.md`](docs/GROUND_RULES.md) 5-1절 참조.
