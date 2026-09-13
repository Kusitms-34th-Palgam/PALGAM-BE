# AGENTS.md

AI 개발 도구가 이 저장소에서 작업할 때 따르는 규칙이다.
특정 도구에 종속되지 않는다.

## 먼저 읽을 문서

| 문서 | 언제 |
|---|---|
| `docs/PRD.md` | 무엇을 만드는지 확인할 때 |
| `docs/specs/*.md` | 기능 동작과 완료 조건을 확인할 때 (**구현 전 필수**) |
| `docs/decisions/*.md` | 기술 선택 이유를 확인할 때 |
| `docs/GROUND_RULES.md` | 개발 원칙 전반 |
| `CONTRIBUTING.md` | 브랜치·커밋·PR 절차 |

**이 문서들이 기준이다.** AI 도구가 만든 Plan, Memory, 세션 기록은 팀의 기준 문서가 아니다.

## 작업 전

1. 관련 Spec을 읽는다. Spec이 없는 기능은 구현하기 전에 Spec 작성 여부를 먼저 확인한다.
2. 기존 코드의 패턴을 확인한다. 같은 목적의 규칙을 병렬로 새로 만들지 않는다.
3. **Spec과 다른 구현이 더 낫다고 판단되면 바로 구현하지 않는다.** 요구사항 변경이 필요한지 먼저 확인한다.

## 코드 규칙

### 패키지 경계

최상위는 계층, 그 아래를 도메인으로 나눈다.

```
com.palgam
├── api/            컨트롤러 + 요청/응답 DTO
│   └── collection/ analysis/ trend/
├── application/    서비스 + Python 수집·분석 서버 연동
│   ├── collection/
│   ├── analysis/
│   └── trend/
├── domain/         엔티티 + Repository + 도메인 규칙
│   └── collection/ analysis/ trend/
└── global/         공통 설정, 응답 형식, 예외 처리
```

| 계층 | 책임 | 넣지 않을 것 |
|---|---|---|
| `api` | 컨트롤러, HTTP 요청·응답, 입력 검증 | 수집 로직, 점수 계산 |
| `application` | 서비스, 유스케이스 실행, 트랜잭션 경계, Python 서버 연동 | 제품의 판단 규칙 |
| `domain` | 엔티티, Repository, 상태 전이, 판단 규칙 | Python 서버 DTO, 클라이언트 |
| `global` | 공통 설정, 응답 형식, 예외 처리, 로깅 | 도메인 메서드 |

- **import 방향은 `api → application → domain` 한 방향이다.** `domain`은 상위 계층을 모른다.
- **수집·분석 실행과 외부 API·AI 호출은 Python 서버가 담당한다.** Java 애플리케이션에 수집기, AI 클라이언트, 프롬프트를 추가하지 않는다.
- Python 서버 연동의 URL·인증·요청·응답·타임아웃·실패 처리는 구현 전에 관련 Spec으로 합의한다.
- 도메인 간 엔티티 참조는 현재 허용한다. 경계가 문제되면 조회 전용 인터페이스로 조인다.

### 하지 않을 것

- `Service` 하나당 `ServiceImpl` 하나를 기계적으로 만들지 않는다. 구현이 여럿이거나 외부 의존성을 분리할 때만 인터페이스를 둔다.
- 계층 아래를 도메인으로 나눈다. `api/CollectionController.java`처럼 도메인 폴더 없이 평시화하지 않는다.
- 필드 주입(`@Autowired` 필드)을 쓰지 않는다. 생성자 주입을 쓴다.
- 엔티티를 API 응답으로 그대로 반환하지 않는다. DTO를 쓴다.
- **`ddl-auto`를 `validate` 외의 값으로 바꾸지 않는다.** 스키마는 Flyway가 소유한다.
- 되돌릴 수 없는 마이그레이션을 기존 파일 수정으로 처리하지 않는다. 새 버전 파일을 추가한다.

### 응답과 오류 처리

모든 응답은 `ApiResponse`를 쓴다.

```json
{ "success": true,  "data": { } }
{ "success": false, "error": { "code": "COMMON_001", "message": "...", "detail": { } } }
```

- **새 에러는 `global/error/ErrorCode`에 `DOMAIN_NNN` 형식으로 추가한다.** 기존 코드 문자열을 재사용하거나 의미를 바꾸지 않는다. 클라이언트 계약이다.
- 의도된 실패는 `BusinessException(ErrorCode, detail)`을 던진다.
- 컨트롤러에 try-catch를 두지 않는다. 변환은 `GlobalExceptionHandler`가 한다.
- `ResponseEntity.status(...)`로 상태 코드를 직접 조립하지 않는다. `ErrorCode`가 상태를 가진다.
- **내부 예외 메시지를 응답에 그대로 싹지 않는다.** 예상하지 못한 예외는 `eventId`만 내려준다.

### 로깅

| 상황 | 수준 | 스택트레이스 |
|---|---|---|
| 의도된 실패 | WARN | 없음 |
| 예상하지 못한 실패 | ERROR | 포함 |

- `LoggingUtil.logBusinessError` / `logUnexpectedError`를 쓴다. 직접 포맷팅하지 않는다.
- MDC 키(`traceId`, `eventId`, `clientIp`)는 `MdcLoggingFilter`가 관리한다. 임의로 `MDC.put`하지 않는다.
- **인증정보·개인정보·요청 본문 전체를 로그에 찍지 않는다.**

## 데이터와 외부 연동

- **인증정보를 코드·설정 파일·커밋·로그·에러 응답에 남기지 않는다.** 환경변수로 주입한다.
- Python 서버가 수행하는 수집·분석의 세부 규칙은 이 레포에 중복 정의하지 않는다. Java와 Python 서버 사이의 계약만 관련 Spec으로 관리한다.

## 검증

```sh
./gradlew build     # 컴파일 + 테스트
./gradlew test
```

- 변경한 동작을 검증하는 테스트를 포함한다.
- **필수 CI는 Python 수집·분석 서버, 외부 API, 유료 AI 호출 없이 통과해야 한다.** Python 서버 연동은 계약 기반 테스트로 검증한다.
- 버그 수정은 재현 회귀 테스트를 포함한다.
- **실패하는 테스트를 삭제하거나 무력화해서 통과시키지 않는다.**

## 보고

- 실행한 명령, 결과, **실행하지 못한 검증과 그 이유**를 구분해서 보고한다.
- 실행하지 않은 검증을 실행했다고 적지 않는다.
- 구현하지 않은 것을 완료로 보고하지 않는다. 스텁이나 TODO만 있는 코드를 기능으로 보고하지 않는다.

## 문서 반영

코드와 문서가 충돌하면 **코드를 기준으로 문서를 자동 수정하지 않는다.**
어떤 동작이 올바른 요구사항인지 확인한 뒤 잘못된 쪽을 수정한다.

Spec 수정이 필요한 변경(사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책, 완료 조건)은 **같은 PR에서** 문서를 갱신한다.
