# 최근 본 블록 목록 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

로그인한 사용자가 최근에 조회한 Block 목록을 조회한다. userId를 요청 파라미터로 받지 않고, `Authorization: Bearer <accessToken>`으로 인증된 사용자 본인의 기록만 반환한다.

"최근 조회" 기록은 이 API가 아니라 `GET /api/blocks/{id}`(Block 상세 조회) 호출 시점에 자동으로 남는다 (`BlockQueryService.findBlock()`이 매번 `recent_block_view`를 upsert). 이 문서는 그 기록을 읽는 조회 API만 다룬다.

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/users/me/recent-signals` 요청(선택적으로 `businessDivision` 쿼리 파라미터 포함)
2. `businessDivision`이 주어지면 그 사업부의 Block으로 먼저 필터링한 뒤, 서버가 accessToken의 subject(userId)로 `recent_block_view`를 `viewed_at` 내림차순 최신 20개 조회. 주어지지 않으면 필터링 없이 전체 사업부 대상으로 동일하게 조회
3. 각 항목에 Block 정보(title/businessDivision/keywords) + 최신 BlockDetailSnapshot의 overallScore + 현재 사용자의 북마크 여부를 합쳐 반환

## API 계약

### `GET /api/users/me/recent-signals`

**요청**

Header: `Authorization: Bearer <accessToken>`

| 필드명 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| businessDivision | STRING | N | 필터링할 사업부(`LIVING_SOLUTION`/`KITCHEN_SOLUTION`/`BUILTIN_COOKING`/`COMPONENT_SOLUTION`). 생략하면 전체 사업부 대상 |

**응답 (200)**

```json
{
  "success": true,
  "data": [
    {
      "blockId": 12,
      "title": "Roborock Saros Z70 기계팔 청소기",
      "businessDivision": "LIVING_SOLUTION",
      "overallScore": 35.71,
      "keywords": ["robot_vacuum", "로봇팔"],
      "isBookmarked": true,
      "viewedAt": "2026-09-16T10:00:00Z"
    }
  ]
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공(기록 없으면 빈 배열) |
| 400 | `businessDivision`이 정의된 코드가 아님 (`COMMON_001`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data[]` | (필터링됐다면 그 사업부 기록 중) 최신 20개, `viewed_at` 내림차순(가장 최근 본 것이 먼저) |
| `businessDivision` 쿼리 파라미터 | 지정하면 그 사업부의 Block만 대상으로 **먼저 필터링한 뒤** 그 안에서 최신 20개를 뽑는다(전체 최신 20개를 뽑고 나서 거르는 게 아니다) |
| `data[].businessDivision` | 그 Block의 사업부 코드. 응답에 `relationType`은 내려가지 않는다 |
| `data[].overallScore` | 해당 Block의 최신 버전 BlockDetailSnapshot 점수. 분석이 없거나 미산출이면 `null` (`0`과 다름) |
| `data[].isBookmarked` | 요청한 사용자 기준 북마크 여부(다른 사용자의 북마크는 반영 안 됨) |
| `data[].viewedAt` | 마지막으로 그 Block을 본 시각. 같은 Block을 다시 보면 갱신되고 목록 순서도 그만큼 앞으로 온다(재삽입이 아니라 UPSERT) |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| 조회 기록이 하나도 없음 | 200, `data: []` (에러 아님) |

## Acceptance Criteria

- [ ] 유효한 accessToken으로 요청 시 최근 조회 목록을 `viewedAt` 내림차순으로 반환한다
- [ ] 21개 이상 조회 기록이 있어도 최신 20개까지만 반환한다
- [ ] `businessDivision`을 지정하면 그 사업부의 Block만 반환하고, 필터링 후 최신 20개 제한이 적용된다
- [ ] `businessDivision`을 생략하면 기존처럼 전체 사업부 대상으로 반환한다
- [ ] `businessDivision`이 정의된 코드가 아니면 `ApiResponse` 형식으로 400(`COMMON_001`)을 반환한다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다
- [ ] 북마크 여부가 요청한 사용자 기준으로 정확히 반영된다 (다른 사용자의 북마크는 영향 없음)
- [ ] 최신 분석이 없는 Block은 `overallScore`가 `null`로 나온다
- [ ] 각 항목이 `businessDivision`을 반환하고 `relationType`을 반환하지 않는다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
