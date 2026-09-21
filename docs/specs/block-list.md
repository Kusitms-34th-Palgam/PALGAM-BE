# 블록 목록 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

시드 풀 Block을 페이지 단위로 조회한다. `keyword`를 지정하면 title에 그 문자열이 포함된 Block만 필터링해서 같은 페이지네이션으로 반환한다 — 검색창 입력을 이 API 하나로 처리한다.

## 동작

1. 클라이언트가 `Authorization: Bearer <accessToken>`과 함께 `GET /api/blocks` 요청(선택적으로 `page`/`size`/`keyword`)
2. `keyword`가 주어지면 title에 그 문자열이 포함된(대소문자 무시) Block만 대상으로, 없으면 전체 Block을 대상으로 조회
3. 각 Block마다 최신 version 분석의 점수·사업부·메가트렌드·북마크 여부·댓글 수를 합쳐 반환
4. `page`/`size` 페이지네이션은 검색 결과에도 동일하게 적용

## API 계약

### `GET /api/blocks`

**요청**

Header: `Authorization: Bearer <accessToken>`

| 필드명 | 타입 | 필수 | 설명 |
| --- | --- | --- | --- |
| page | Number | N | 페이지 번호입니다. 기본값은 `0`입니다. |
| size | Number | N | 페이지당 조회 건수입니다. 기본값은 `20`, 최대 `100`입니다. |
| keyword | String | N | 검색 키워드입니다. Block 제목에 해당 문자열이 포함된 결과만 반환합니다(대소문자 구분 없음). 생략하면 전체 목록을 반환합니다. |

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "items": [
      {
        "id": 12,
        "title": "Roborock Saros Z70 기계팔 청소기",
        "summary": "로봇팔 탑재 로봇청소기",
        "businessDivision": "LIVING_SOLUTION",
        "megaTrends": [{ "id": 1, "name": "1인 가구" }],
        "keywords": ["robot_vacuum", "로봇팔"],
        "overallScore": 70.67,
        "coverage": 1.00,
        "scoreStatus": "SCORED",
        "bookmarked": false,
        "commentCount": 3,
        "analyzedAt": "2026-09-16T10:00:00Z"
      }
    ],
    "totalCount": 128,
    "page": 0,
    "size": 20,
    "assessmentNotice": null
  }
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공(검색 결과 없으면 `items: []`, `totalCount: 0`) |
| 400 | `size`가 허용 범위(1~100)를 벗어남 (`COMMON_001`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `keyword` | title 부분 일치, 대소문자 구분 없음. 생략/빈 문자열은 필터 없음과 같다 |
| `data.totalCount` | `keyword` 필터를 만족하는 전체 Block 수(현재 페이지 건수가 아니다) |
| `data.items[].overallScore` | 해당 Block의 최신 version 분석 점수. `null`이면 미산출, `0.00`은 측정된 값 |
| `data.items[].businessDivision` | Block의 사업부 코드. 응답에 `relationType`은 내려가지 않는다 |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| `size`가 1~100 범위 밖 | 400, `COMMON_001` |
| `keyword`에 매칭되는 Block이 하나도 없음 | 200, `items: []` (에러 아님) |

## Acceptance Criteria

- [ ] `keyword`로 검색하면 title에 그 문자열을 포함한 Block만 반환된다
- [ ] `keyword`는 대소문자를 구분하지 않는다
- [ ] `keyword`를 생략하거나 빈 문자열이면 전체 목록을 반환한다
- [ ] 검색 결과에도 `page`/`size` 페이지네이션이 정상 적용된다
- [ ] 목록 항목은 `businessDivision`을 반환하고 `relationType`을 반환하지 않는다
- [ ] 토큰 없이 요청 시 `ApiResponse` 형식으로 401을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
