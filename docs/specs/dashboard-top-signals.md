# 주목할 시드 순위 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

대시보드 "주목할 시드" 위젯용. 사업부 기준(내 사업부/전체 사업부)으로 점수가 높은 시드(Block) 상위 4개를 순위와 함께 조회한다. 각 시드는 7일 전 시점 대비 점수 증감(`scoreChange`)을 함께 보여준다.

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/dashboard/top-signals`(옵션: `businessScope`) 요청
2. `businessScope=MY_DIVISION`(기본값)이면 요청한 사용자의 소속 사업부, `ALL`이면 전체 사업부를 대상으로 한다
3. 최신 `overallScore`가 있는 Block만 대상으로 점수 내림차순 상위 4개를 뽑는다(미산출 Block은 순위에 안 낀다)
4. 각 Block마다 "정확히 7일 전 시점 기준 최신" `overallScore`를 찾아 오늘 점수와의 차이를 `scoreChange`로 계산한다

## API 계약

### `GET /api/dashboard/top-signals`

**요청**

Header: `Authorization: Bearer <accessToken>`

| 파라미터 | 필수 | 설명 |
|---|---|---|
| `businessScope` | 아니오 | `MY_DIVISION`(기본값) 또는 `ALL` |

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "items": [
      { "rank": 1, "id": 101, "title": "반려동물 털 전용 캐슐 청소기", "businessDivision": "LIVING_SOLUTION", "overallScore": 96, "scoreChange": 2 },
      { "rank": 2, "id": 102, "title": "3드럼 세탁기", "businessDivision": "LIVING_SOLUTION", "overallScore": 93, "scoreChange": null },
      { "rank": 3, "id": 103, "title": "스마트 손잡이", "businessDivision": "COMPONENT_SOLUTION", "overallScore": 72, "scoreChange": -5 },
      { "rank": 4, "id": 104, "title": "전자동 커피머신", "businessDivision": "KITCHEN_SOLUTION", "overallScore": 61, "scoreChange": 0 }
    ]
  }
}
```

`items`는 최대 4개다. 점수가 있는 Block이 4개 미만이면 그만큼만 반환한다(0개면 `items: []`).

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공 |
| 400 | `businessScope`가 `MY_DIVISION`/`ALL`이 아님 (`COMMON_001`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data.items[].rank` | 1부터 시작하는 순위. 이 응답 안에서만 유효하다(전체 DB 상 고정 순위 아님) |
| `data.items[].businessDivision` | 그 Block의 사업부 코드. 응답에 `relationType`은 내려가지 않는다 |
| `data.items[].overallScore` | 그 Block의 최신 버전 분석 점수. `null`인 Block(미산출)은 이 목록에 아예 나오지 않는다 |
| `data.items[].scoreChange` | 오늘 기준 `overallScore` − 정확히 7일 전 시점 기준 그때까지의 최신 `overallScore`. 양수면 상승, 음수면 하락, `0`이면 변화 없음. **7일 전 시점에 그 Block의 분석 이력이 아예 없었으면 `null`**이다(신규 등록 등) — `0`과 다른 의미다 |
| `businessScope=MY_DIVISION`인데 요청한 사용자의 소속 사업부가 미배정(`null`)인 경우 | `items: []`. "내 사업부"가 정의되지 않았으니 걸릴 Block도 없다 |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| `businessScope` 값이 `MY_DIVISION`/`ALL`이 아님 | 400, `COMMON_001` |

## Acceptance Criteria

- [ ] `businessScope=MY_DIVISION` 요청 시 로그인 사용자 사업부의 시드만 상위 4개 반환
- [ ] `businessScope=ALL` 요청 시 전체 사업부 기준 상위 4개 반환
- [ ] `businessScope` 생략 시 `MY_DIVISION`으로 동작
- [ ] `scoreChange`가 정확히 7일 전 시점 기준 최신 점수 대비 증감으로 계산된다(양수=상승, 음수=하락)
- [ ] 7일 전 시점에 분석 이력이 없는 Block은 `scoreChange`가 `null`로 반환된다
- [ ] 최신 `overallScore`가 없는(미산출) Block은 순위에 포함되지 않는다
- [ ] 각 항목이 `businessDivision`을 반환하고 `relationType`을 반환하지 않는다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
