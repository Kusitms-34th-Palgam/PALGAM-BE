# 홈 대시보드 요약 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

홈 진입 시 상단에 보여줄 요약 정보를 한 번에 반환한다: 인사말에 쓸 사용자 이름, 지난 방문 이후 신규 시드 수, 신규/급상승/고득점 Signal 카운트(전주 대비 증감 포함), 고득점 Block 기반 AI 주간 동향 요약, overallScore 5단계 분포.

집계 대상은 사업부 구분 없이 전체 Block이다(사업부별 필터는 없음).

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/dashboard/summary` 요청
2. 서버가 accessToken의 subject(userId)로 사용자를 조회하고, **갱신 전** `users.last_visited_at` 기준으로 그 이후 생성된 Block 수(`newSeedCountSinceLastVisit`)를 계산한다
3. `users.last_visited_at`을 지금 시각으로 갱신한다(이 조회 자체가 "방문"이다)
4. 이번 주(월요일 0시 KST~지금) 신규 Block 수, 급상승 Block 수, 고득점 Block 수를 계산하고, 각각 지난주 같은 기준값과 비교해 `weekOverWeekChange`를 함께 반환한다
5. 이번 주(월요일 기준) `weekly_insight`(전체 사업부, `business_division IS NULL`)에 이미 저장된 요약이 있으면 그걸 반환하고, 없으면 고득점 Block 상위 5개의 제목+요약을 입력으로 Claude Haiku를 호출해 공백 포함 최대 150자 요약을 생성한 뒤 저장하고 반환한다
6. 전체 Block의 최신 overallScore를 5단계 구간별로 집계해 반환한다

## API 계약

### `GET /api/dashboard/summary`

**요청**

Header: `Authorization: Bearer <accessToken>`

Query/Path Params, Request Body 없음.

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "userName": "박도현",
    "newSeedCountSinceLastVisit": 5,
    "newSignalCount": { "count": 12, "weekOverWeekChange": 3 },
    "risingSignalCount": { "count": 8, "weekOverWeekChange": -2 },
    "highScoreSignalCount": { "count": 4, "weekOverWeekChange": 1 },
    "weeklyTrendSummary": "이번 주는 반려동물 관련 스마트 기기 신호가 두드러졌다...",
    "scoreDistribution": [
      { "tier": 1, "count": 10 },
      { "tier": 2, "count": 20 },
      { "tier": 3, "count": 15 },
      { "tier": 4, "count": 8 },
      { "tier": 5, "count": 3 }
    ]
  }
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공 |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |
| 404 | accessToken은 유효하나 유저가 없음 (`COMMON_004`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `userName` | 요청한 사용자의 이름. 인사말은 프런트에서 조합한다("안녕하세요, {userName}님" 등) |
| `newSeedCountSinceLastVisit` | **갱신 전** `last_visited_at` 이후 생성된 Block 수. 첫 방문(`last_visited_at`이 `NULL`)이면 `0` |
| `newSignalCount.count` | 이번 주(월요일 0시 KST~지금) 생성된 Block 수 |
| `newSignalCount.weekOverWeekChange` | 이번 주 카운트 − 지난주(월요일 0시~이번 주 월요일 0시) 카운트 |
| `risingSignalCount.count` | 지금 시점 최신 overallScore가 **지난주 월요일 0시** 시점 최신 overallScore보다 큰 Block 수. 지난주 월요일 이전 분석 이력이 없는 Block(신규 Block)은 비교 대상이 없어 자동 제외 |
| `risingSignalCount.weekOverWeekChange` | 같은 비교를 한 주 앞으로 당겨 계산한 값과의 차이 — "이번 주 월요일 0시 시점 최신 overallScore가 2주 전 월요일 0시 시점보다 큰 Block 수"를 빼서 구한다 |
| `highScoreSignalCount.count` | 지금 시점 최신 overallScore가 `dashboard.high-score-threshold`(설정값, 기본 `46`) 이상인 Block 수 |
| `highScoreSignalCount.weekOverWeekChange` | 이번 주 카운트 − "이번 주 월요일 0시(=지난주 마지막 시점)" 스냅샷 기준 같은 조건 카운트 |
| `weeklyTrendSummary` | 고득점 Block(overallScore ≥ 임계값) 상위 5개의 제목+요약을 입력으로 Claude Haiku가 생성한, 공백 포함 최대 150자 한국어 요약(모델이 지시를 안 지켜 더 길게 나올 수는 있다 — 서버가 강제로 자르지는 않는다). 주 1회 생성해 `weekly_insight`(전체 사업부)에 캐시한다. 고득점 Block이 하나도 없거나, `CLAUDE_API_KEY`가 설정되지 않았거나, 호출이 실패하면 `null`(이 경우 캐시하지 않아 다음 요청에서 다시 시도한다) |
| `scoreDistribution` | 최신 overallScore가 있는 Block 전부의 점수 분포. `tier` 1~5, 구간은 아래 표. **overallScore가 없는 Block은 집계에서 빠진다** — 5개 `count`의 합은 "최신 분석이 있는 Block 수"와 같고, 전체 Block 수와는 다를 수 있다 |

**`scoreDistribution` 구간**

| tier | 구간 |
|---|---|
| 1 | `= 0` |
| 2 | `0` 초과 ~ `20` 미만 |
| 3 | `20` ~ `34` 미만 |
| 4 | `34` ~ `46` 미만 |
| 5 | `46` 이상 |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| accessToken은 유효하나 유저가 없음 | 404, `COMMON_004` |
| `CLAUDE_API_KEY` 미설정 또는 Claude Haiku 호출 실패 | 요청 전체는 200으로 정상 응답하고 `weeklyTrendSummary`만 `null` — AI 요약은 부가 기능이라 실패해도 나머지 데이터는 내려가야 한다 |

## Acceptance Criteria

- [ ] 각 카운트(신규/급상승/고득점)가 정의된 기준대로 정확히 집계된다
- [ ] `newSeedCountSinceLastVisit`이 갱신 전 `users.last_visited_at` 기준으로 정확히 계산되고, 조회 후 `last_visited_at`이 갱신된다
- [ ] `weekOverWeekChange`가 이번 주/지난 주 스냅샷 차이로 정확히 계산된다
- [ ] `weeklyTrendSummary`가 주 1회만 생성되고(같은 주 재요청 시 캐시된 값 재사용), 고득점 Block 기반 공백 포함 최대 150자 요약으로 나온다
- [ ] 고득점 Block이 없거나 AI 호출이 실패해도 `weeklyTrendSummary`만 `null`이고 나머지 응답은 정상이다
- [ ] `scoreDistribution`의 5개 count 합이 "최신 분석이 있는 Block 수"와 일치한다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다
- [ ] accessToken은 유효하나 유저가 없으면 404를 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
