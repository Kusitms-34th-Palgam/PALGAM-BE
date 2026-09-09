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

필수 CI는 실제 외부 API 호출이나 유료 AI 호출 없이 통과해야 한다.
실제 연동 확인과 모델 품질 평가는 별도 통합 테스트로 분리한다.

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

기술 계층이 아니라 기능으로 먼저 나눈다.

```
com.palgam
├── collection/     외부 자료 수집
├── analysis/       수집 문서 해석, 그룹화, 점수 계산
├── trend/          사용자에게 제공할 트렌드 조회
└── shared/         실제로 여러 기능이 공유하는 기술 요소
```

각 기능 내부는 `api` → `application` → `domain` / `infrastructure`.
경계 규칙은 [`docs/GROUND_RULES.md`](docs/GROUND_RULES.md) 5절 참조.
