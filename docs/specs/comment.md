# 댓글 작성/삭제/목록 조회

> 기능 수준 Source of Truth.
> 사용자에게 보이는 동작, 비즈니스 규칙, API 계약, 데이터 의미, 예외 정책,
> Acceptance Criteria가 바뀌면 **같은 PR에서** 이 문서를 수정한다.

## 개요

로그인한 사용자가 Block에 댓글을 작성·삭제하고, 댓글 목록을 조회한다. 댓글은 독립된 top-level 리소스(`/api/comments`)로 다룬다 — Block 하위 경로가 아니다. 삭제는 작성자 본인만 가능하다.

## 동작

**작성**

1. 클라이언트가 `POST /api/comments`로 `blockId`와 `content` 요청
2. 서버가 accessToken의 subject(userId)를 작성자로 저장하고 새 댓글의 `id`를 반환

**삭제**

1. 클라이언트가 `DELETE /api/comments/{commentId}` 요청
2. 서버가 그 댓글의 작성자가 요청한 사용자 본인인지 확인 후 삭제

**목록 조회**

1. 클라이언트가 `GET /api/comments`(옵션: `blockId`) 요청
2. `blockId`를 생략하면 전체 댓글, 지정하면 그 Block의 댓글만 최신순으로 반환

## API 계약

### `POST /api/comments`

**요청**

Header: `Authorization: Bearer <accessToken>`

```json
{
  "blockId": 12,
  "content": "이거 저희 사업부에서도 검토해볼 만한데요"
}
```

**응답 (200)**

```json
{ "success": true, "data": { "id": 34 } }
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 작성 성공 |
| 400 | `blockId` 누락 또는 `content` 공백 |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |
| 404 | `blockId`에 해당하는 Block이 없음 (`BLOCK_001`) |

### `DELETE /api/comments/{commentId}`

**요청**

Header: `Authorization: Bearer <accessToken>`

**응답 (200)**

```json
{ "success": true, "data": null }
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 삭제 성공 |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |
| 403 | 본인이 작성하지 않은 댓글을 삭제하려 함 (`AUTH_003`) |
| 404 | `commentId`에 해당하는 댓글이 없음 (`COMMENT_001`) |

### `GET /api/comments`

**요청**

Header: `Authorization: Bearer <accessToken>`

| 파라미터 | 필수 | 설명 |
|---|---|---|
| `blockId` | 아니오 | 지정하면 그 Block의 댓글만. 생략하면 전체 댓글 |

**응답 (200)**

```json
{
  "success": true,
  "data": [
    {
      "id": 34,
      "blockId": 12,
      "blockTitle": "Roborock Saros Z70 기계팔 청소기",
      "authorName": "박도현",
      "content": "이거 저희 사업부에서도 검토해볼 만한데요",
      "createdAt": "2026-09-18T09:00:00Z",
      "isDeletable": true
    }
  ]
}
```

**상태 코드**

| 코드 | 조건 |
|---|---|
| 200 | 조회 성공(댓글 없으면 `data: []`) |
| 401 | 인증되지 않은 요청 (`AUTH_002`) |

## 데이터 의미

| 필드 | 의미 |
|---|---|
| `data[].isDeletable` | 요청한 사용자 본인이 작성한 댓글인지. `true`일 때만 그 사용자가 `DELETE`를 호출할 수 있다 |
| `data[].blockTitle` | 조회 시점 Block의 제목. Block이 나중에 바뀌면 최신 값으로 보인다(작성 시점 스냅샷 아님) |
| 정렬 | 최신 댓글이 먼저(`createdAt` 내림차순) |

## 예외 처리

| 상황 | 동작 |
|---|---|
| accessToken 없음/만료/위조 | 401, `AUTH_002`, `AuthenticationEntryPoint`가 `ApiResponse` 형식으로 응답 |
| 작성 시 존재하지 않는 `blockId` | 404, `BLOCK_001` |
| 삭제 시 존재하지 않는 `commentId` | 404, `COMMENT_001` |
| 본인이 작성하지 않은 댓글 삭제 시도 | 403, `AUTH_003` |

## Acceptance Criteria

- [ ] 댓글 작성 성공 시 `data.id`를 반환하고, 목록 조회에 나타난다
- [ ] 존재하지 않는 `blockId`로 작성 시 404를 반환한다
- [ ] 본인 댓글 삭제 성공 시 200을 반환하고, 목록 조회에서 사라진다
- [ ] 타인의 댓글을 삭제하려 하면 403(`AUTH_003`)을 반환한다
- [ ] 존재하지 않는 `commentId`를 삭제하려 하면 404(`COMMENT_001`)를 반환한다
- [ ] `blockId` 없이 조회하면 전체 댓글, 지정하면 해당 Block 댓글만 반환된다
- [ ] 목록의 `isDeletable`이 요청한 사용자 기준으로 정확히 반영된다
- [ ] 토큰 없이 세 API 모두 요청 시 `ApiResponse` 형식으로 401을 반환한다

## 관련 Decision

- `docs/decisions/004-jwt-authentication.md`
