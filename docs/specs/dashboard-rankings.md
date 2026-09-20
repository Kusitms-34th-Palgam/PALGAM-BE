# 주요 키워드 순위 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

대시보드 "주요 키워드 순위" 위젯용(막대그래프, 8개까지 노출). 전체 Block의 `keywords`(태그) 중 가장 많이 등장한 키워드를 등장 횟수 기준 내림차순으로 상위 8개 조회한다. 사업부·기간 필터는 없다 — 항상 전체 Block 대상이다.

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/dashboard/rankings` 요청
2. 서버가 전체 Block의 `keywords` 배열을 펼쳐 키워드별 등장 횟수를 센다
3. 등장 횟수 내림차순 상위 8개를 순위와 함께 반환한다. 횟수가 같으면 키워드 문자열 오름차순(가나다순)으로 고정한다

## API 계약

### `GET /api/dashboard/rankings`

**요청**

Header: `Authorization: Bearer <accessToken>`

Query/Path Params, Request Body 없음.

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "items": [
      { "rank": 1, "name": "건조기", "count": 20 },
      { "rank": 2, "name": "스타일러", "count": 20 },
      { "rank": 3, "name": "식기세척기", "count": 20 },
      { "rank": 4, "name": "냉장고", "count": 20 },
      { "rank": 5, "name": "로봇청소기", "count": 20 },
      { "rank": 6, "name": "식물재배기", "count": 20 },
      { "rank": 7, "name": "음식물처리기", "count": 20 },
      { "rank": 8, "name": "공기청정기", "count": 20 }
    ]
  }
}
```

전체 Block이 가진 서로 다른 키워드가 8개 미만이면 그만큼만 반환한다(`items`가 8개보다 적을 수 있음).

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공(키워드가 하나도 없으면 `items: []`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data.items[].rank` | 1부터 시작. 이 응답 안에서만 유효하다 |
| `data.items[].name` | `Block.keywords` 배열의 원소 문자열 그대로(대소문자·공백 구분 — 정규화 안 함) |
| `data.items[].count` | 전체 Block 기준 그 키워드가 `keywords` 배열에 등장한 총 횟수. 같은 Block이 같은 키워드를 배열에 중복으로 넣었다면 그만큼 각각 센다 |
| 동률 처리 | `count`가 같으면 `name` 오름차순(가나다순, 코드포인트 기준)으로 정렬해 순위를 고정한다 — 순위가 요청마다 흔들리면 안 되기 때문 |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |

## Acceptance Criteria

- [ ] 상위 8개가 전체 Block.keywords 등장 횟수 기준으로 정확히 집계된다
- [ ] `rank`가 1부터 순서대로 매겨진다
- [ ] 서로 다른 키워드가 8개 미만이면 있는 만큼만 반환된다
- [ ] 동률인 키워드는 가나다순으로 순위가 고정된다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
