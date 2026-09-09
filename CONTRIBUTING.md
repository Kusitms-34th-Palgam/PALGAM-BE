# CONTRIBUTING

개발 원칙은 [`docs/GROUND_RULES.md`](docs/GROUND_RULES.md)에 있다.
이 문서는 **실제 작업 절차**만 다룬다.

---

## 브랜치 전략

```
main   실제 배포 기준 브랜치
dev    개발 통합 브랜치
```

```
Issue → Branch → PR → dev → 통합 테스트 → main
```

- `main`, `dev`는 보호 브랜치다. 직접 Push와 Force Push를 금지한다.
- `dev` → `main` Merge는 릴리즈 시점에 진행한다.

### 브랜치 이름

```
prefix/이슈번호-description-with-dash
```

```
feat/21-trend-collection
fix/32-duplicate-document
refactor/45-analysis-service
docs/51-update-collection-spec
```

브랜치 하나는 가능하면 Issue 하나만 담당한다. 관련 없는 작업을 섞지 않는다.

---

## Prefix

| Prefix | 사용 기준 |
|---|---|
| `feat` | 새로운 기능 추가 |
| `fix` | 버그 수정 |
| `docs` | 문서 수정 |
| `refactor` | 외부 동작 변경 없는 코드 리팩터링 |
| `test` | 테스트 추가 또는 수정 |
| `chore` | 설정, 의존성, 유지보수 |
| `ci` | CI/CD, 빌드, 배포 설정 |

---

## Issue

### 운영 방식

초기에는 팀 전체가 Feature 수준의 Issue를 만들고 담당자를 정한다.
담당자가 관련 Spec을 읽고 개발 가능한 단위로 Sub-Issue를 분리한다.

```
#11 트렌드 수집
├── #21 수집 소스 등록
├── #22 소스별 응답 정규화
├── #23 수집 실행 상태 기록
└── #24 중복 문서 방지
```

### 크기 기준

`Issue 하나 ≒ PR 하나`

구현용 Task/Bug 기준이며, **상위 Feature Issue는 예외**다.
클래스나 메서드 수준으로 잘게 나누지 않는다.

### 제목

```
prefix: 한국어 설명
```

```
feat: 트렌드 수집 실행 기능
fix: 중복 문서 저장 문제 수정
```

### 종료 시점

- Task / Bug: `dev` Merge와 해당 작업 검증 완료 시 종료한다.
- 기본 브랜치 설정상 자동 종료되지 않으면 담당자가 PR 링크를 남기고 직접 닫는다.
- Feature: 하위 작업 완료뿐 아니라 **기능 전체 Acceptance Criteria 충족 시** 종료한다.
- 운영 배포 여부는 릴리즈로 별도 관리한다.

---

## 커밋

### 형식

```
prefix(domain): 한국어 설명
```

```
feat(collection): GitHub 수집 어댑터 추가
fix(analysis): 임베딩 정규화 시 0 벡터 처리
refactor(trend): 조회 서비스 분리
docs(spec): 수집 상태값 정의 추가
```

Subject는 **어떻게 구현했는지보다 무엇이 바뀌었는지**를 쓴다.

### Atomic Commit

- 커밋 하나에는 하나의 논리적 변경만 포함한다.
- 기능 구현, 무관한 리팩터링, 설정 변경, 문서 변경을 섞지 않는다.
- **기능/버그 수정의 테스트는 해당 구현 커밋에 함께 포함한다.**
- 설정·문서 변경은 그 구현에 반드시 필요한 경우에만 같은 커밋에 넣는다.
- 커밋 전 확인:

  ```sh
  git diff --cached --check
  git diff --cached --stat
  ```

- 원자성이 불분명하면 커밋을 나눈다. **단, 커밋을 나누려고 동작하지 않는 중간 상태를 만들지 않는다.**

### Body

필요하면 본문에 **변경 이유**를 쓴다.

```
fix(collection): 외부 API 동시 요청 제한

병렬 요청 증가 시 소스의 Rate Limit을 초과해
간헐적으로 429 응답이 발생했다.

동시 요청 수를 제한해 반복 실패를 방지한다.
```

권장하는 경우:

- 코드만 보면 이유를 알기 어려운 변경
- 특정 제약 때문에 선택한 구현
- 향후 다시 잘못 수정될 가능성이 있는 코드

**장기적으로 유지할 기술적 결정은 커밋에만 남기지 않고 `docs/decisions/`에도 기록한다.**

---

## Pull Request

### 제목

```
prefix: 한국어 설명
```

### 본문

`.github/pull_request_template.md`를 따른다.

### Merge 전 확인

- [ ] 관련 Issue 연결
- [ ] 관련 Spec 확인
- [ ] 필요한 문서 수정
- [ ] 검증 완료
- [ ] AI가 생성한 코드 직접 검토
- [ ] 미해결 blocking 코멘트 없음
- [ ] 필수 CI 통과
- [ ] 작성자 외 1명 이상 승인

승인 이후 코드가 변경되면 재검토한다.

---

## 리뷰

모든 PR은 최소 1명 이상의 리뷰 후 Merge한다.

코멘트 Prefix로 의도를 구분한다.

| Prefix | 의미 |
|---|---|
| `blocking:` | 반드시 수정해야 하는 내용 |
| `suggestion:` | 선택적으로 개선할 수 있는 내용 |
| `question:` | 구현 의도 확인 |
| `nit:` | 사소한 스타일 의견 |

### AI Review

PR 생성 후 AI Review Bot의 피드백을 확인한다. (CodeRabbit, Gemini Code Assist 등)

**모든 피드백을 무조건 반영하지 않는다.**

```
AI 의견
 ↓  Spec과 일치하는가?
 ↓  실제로 재현되는 문제인가?
 ↓  테스트로 확인되는가?
필요한 경우 반영
```

- 반영 여부는 Spec, 재현 결과, 테스트, 기술적 근거로 판단한다.
- **최종 승인 책임은 사람 리뷰어에게 있다.**
- 중요한 지적을 반영하지 않으면 이유를 Conversation에 남긴다.
- 반영한 경우 해당 Conversation을 Resolve한다.

---

## 검증

```sh
./gradlew build
./gradlew test
```

PR에는 **실행한 명령, 결과, 실행하지 못한 검증과 그 이유**를 구분해서 적는다.

상세 기준은 [`docs/GROUND_RULES.md`](docs/GROUND_RULES.md) 7절 참조.
