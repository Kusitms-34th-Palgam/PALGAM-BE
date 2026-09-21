# 북마크 등록/해제/목록 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

로그인한 사용자가 Block을 북마크에 등록·해제하고, 본인이 북마크한 Block 목록을 조회한다. userId를 요청 파라미터로 받지 않고, `Authorization: Bearer <accessToken>`으로 인증된 사용자 본인의 북마크만 대상으로 한다.

## 동작

**등록/해제**

1. 클라이언트가 `POST /api/blocks/{blockId}/bookmark` 또는 `DELETE /api/blocks/{blockId}/bookmark` 요청
2. 서버가 accessToken의 subject(userId)와 `blockId`로 등록 또는 해제

**목록 조회**

1. 클라이언트가 `GET /api/bookmarks`(옵션: `keyword`) 요청
2. 서버가 사용자 본인이 북마크한 Block을 북마크한 시각 내림차순(최근 북마크한 것 먼저)으로 조회
3. `keyword`가 있으면 Block의 `title`/`summary`/`keywords` 중 하나라도 부분일치하는 것만 반환

## API 계약

### `POST /api/blocks/{blockId}/bookmark`

**요청**

Header: `Authorization: Bearer <accessToken>`

**응답 (200)**

```json
{ "success": true, "data": null }
```

이미 북마크된 Block을 다시 등록해도 에러 없이 200이다(idempotent).

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 등록 성공(이미 북마크돼 있던 경우 포함) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |
| 404 | `blockId`에 해당하는 Block이 없음 (`BLOCK_001`) |

### `DELETE /api/blocks/{blockId}/bookmark`

**요청**

Header: `Authorization: Bearer <accessToken>`

**응답 (200)**

```json
{ "success": true, "data": null }
```

북마크돼 있지 않은 Block을 해제해도 에러 없이 200이다(idempotent). `blockId` 자체가 존재하지 않는 Block이어도 200이다 — 어차피 그 사용자의 북마크는 없기 때문이다.

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 해제 성공(원래 북마크 안 돼 있던 경우 포함) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

### `GET /api/bookmarks`

**요청**

Header: `Authorization: Bearer <accessToken>`

| 파라미터 | 필수 | 설명 |
|---|---|---|
| `keyword` | 아니오 | `title`/`summary`/`keywords` 부분일치(대소문자 무시) 검색어. 생략하면 전체 반환 |

**응답 (200)**

```json
{
  "success": true,
  "data": {
    "items": [
      {
        "id": 12,
        "title": "Roborock Saros Z70 기계팔 청소기",
        "businessDivision": "LIVING_SOLUTION",
        "keywords": ["robot_vacuum", "로봇팔"],
        "overallScore": 35.71
      }
    ],
    "totalCount": 1,
    "assessmentNotice": "현재 점수는 일부 축만 측정한 조사 우선순위입니다. 완결된 사업성 점수가 아닙니다."
  }
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공(북마크 없으면 `items: []`, `totalCount: 0`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data.items[].id` | Block의 id (Bookmark 자체의 id 아님) |
| `data.items[].businessDivision` | Block의 사업부 코드. `LIVING_SOLUTION`/`KITCHEN_SOLUTION`/`BUILTIN_COOKING`/`COMPONENT_SOLUTION` 중 하나 |
| `data.items[].overallScore` | 최신 version BlockAnalysis의 종합 점수. 미산출이면 `null`이며 측정값 `0.00`과 구분한다 |
| `data.totalCount` | `items`의 개수(페이지네이션 없음) |
| `data.assessmentNotice` | 블록 목록과 동일한 전체 데이터 기준 잠정평가 안내 문구. 안내 조건에 해당하지 않으면 `null` |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| 등록 시 존재하지 않는 `blockId` | 404, `BLOCK_001` |
| 해제 시 존재하지 않는 `blockId` 또는 북마크 안 돼 있음 | 200(에러 아님) |
| 이미 북마크된 Block 재등록 | 200(에러 아님) |

## Acceptance Criteria

- [ ] 등록 성공 시 200을 반환하고, 목록 조회에 그 Block이 나타난다
- [ ] 이미 북마크된 Block을 재등록해도 200을 반환한다(중복 저장 안 됨)
- [ ] 해제 성공 시 200을 반환하고, 목록 조회에서 그 Block이 사라진다
- [ ] 북마크돼 있지 않은(존재하는) Block을 해제해도 200을 반환한다
- [ ] 존재하지 않는 `blockId`를 해제해도 200을 반환한다
- [ ] `keyword`로 title/summary/keywords 부분일치 검색이 동작한다
- [ ] 목록은 최근 북마크한 순서(내림차순)로 반환된다
- [ ] 각 항목에 사업부와 최신 version의 종합 점수가 반환되고, `relationType`과 `lgConnection`은 반환되지 않는다
- [ ] 분석 미산출 점수는 `null`, 측정값 `0.00`은 0으로 반환된다
- [ ] 블록 목록과 동일한 조건과 문구의 `assessmentNotice`가 반환된다
- [ ] 토큰 없이 세 API 모두 요청 시 `ApiResponse` 형식으로 401을 반환한다
- [ ] 다른 사용자의 북마크는 서로 영향을 주지 않는다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
