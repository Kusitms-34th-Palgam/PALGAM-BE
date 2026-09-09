# CLAUDE.md

이 저장소의 작업 규칙은 [`AGENTS.md`](AGENTS.md)를 따른다.

작업 시작 전 다음 순서로 읽는다.

1. `AGENTS.md` — 코드 규칙, 경계, 검증 기준
2. `docs/specs/` — 구현할 기능의 동작과 완료 조건
3. `docs/GROUND_RULES.md` — 판단이 필요할 때의 원칙

## Claude Code 전용

- 계획 수립 결과(Plan)와 세션 메모리는 **이 저장소의 기준 문서가 아니다.** 유지할 결정은 `docs/decisions/`에 남긴다.
- 커밋과 PR은 `CONTRIBUTING.md`의 형식을 따른다.
- 커밋 전 확인:

  ```sh
  git diff --cached --check
  git diff --cached --stat
  ```

  staged 변경이 하나의 의도인지 확인한다. 불분명하면 커밋을 나눈다.
