# 블록 조회 API 명세

> 목록·개수·상세 조회의 계약이다. 모든 성공 응답은 `{ "success": true, "data": ... }`로 감싼다.
> Python 파이프라인은 산출·적재를, Spring은 공유 DB 조회를 담당한다. Spring은 상세 점수의 계산·보정·결측 대체를 하지 않는다.

## 목록과 개수 조회

- **GET** `/api/blocks?page=0&size=20`: 기존 카드 목록 계약을 유지한다. `overallScore`, `coverage`, `scoreStatus`는 최신 `block_analysis`의 기존 5축 우선순위 점수다.
- **GET** `/api/blocks/counts`: 기존 `relationType`별 집계 계약을 유지한다. `null` relationType은 `UNCLASSIFIED`로만 집계한다.
- 목록의 기존 `overallScore`와 아래 상세 `overall.score`는 산식·상태·비교 가능성이 다르므로 서로 대체하거나 섞지 않는다.

## 상세 조회

- **GET** `/api/blocks/{blockId}`
- 인증이 필요하다.
- 카드별 추가 API 없이 이 한 응답으로 모든 상세 섹션을 렌더링한다. 접힘 상태와 노출 순서는 클라이언트 책임이다.
- 최신 `block_detail_snapshot.version` 하나를 사용한다. 이전 `block_analysis`나 `block_axis_assessment`는 상세 응답에 포함하지 않는다.
- 존재하는 Block은 상세 스냅샷이 없어도 200이다. 이 경우 `overall={score:null,status:"PENDING",summary:null}` 및 `customerEvidence/market/lgOpportunity=null`이다.
- 존재하지 않는 Block만 404 `BLOCK_001`이다. 성공한 상세 조회는 사용자·Block 조합의 `recent_block_view`를 한 번 upsert하며, 404·목록·개수 조회는 기록하지 않는다.

```json
{
  "success": true,
  "data": {
    "id": 101,
    "name": "블록명",
    "businessType": "LIVING_SOLUTION",
    "keywords": ["키워드"],
    "overall": {"score": 72.34, "status": "READY", "summary": "종합 판단"},
    "customerEvidence": {
      "score": 70.0,
      "axes": [{"name": "축명", "score": 68.0, "reason": "근거", "tone": "POSITIVE"}],
      "channels": ["채널"],
      "evidence": [{"title": "근거 제목", "date": "2026-09-01", "summary": "요약", "url": "https://example.com"}]
    },
    "market": {
      "score": 75.0,
      "name": "시장명", "scope": "범위",
      "currentSize": {"year": 2025, "value": 123.45, "unit": "USD_MILLION"},
      "historicalCagr": null, "historicalCagrNote": "비교 가능한 과거 데이터 없음",
      "recentGrowth": 8.4, "recentGrowthPeriod": "2024-2025", "forecastCagr": 10.2,
      "series": [{"year": 2025, "value": 123.45, "unit": "USD_MILLION"}],
      "source": {"name": "출처명", "url": "https://example.com/market"}
    },
    "lgOpportunity": {
      "score": 71.5, "judgment": "판단", "technologyFit": 80.0,
      "customerChannelFit": 70.0, "portfolioFit": 65.0,
      "business": "사업 설명", "customerTask": "고객 과업", "productGap": "제품 공백",
      "competitorActivity": "경쟁 활동", "relatedProducts": [],
      "relatedTechnologies": [], "internalChecks": {}
    }
  }
}
```

## 상세 상태·null 계약

| 상태 | 의미와 점수 규칙 |
|---|---|
| `PENDING` | 스냅샷이 아직 없다. 상세 섹션은 `null`이다. |
| `PARTIAL` | 일부 산식 입력만 있다. 결측을 `0`으로 대치하지 않으며 해당 결과 점수는 `null`이다. |
| `READY` | E5, M, F, 경쟁공백, O, Overall이 모두 저장됐다. READY 스냅샷은 고객 근거 축 5개를 가져야 한다. |
| `NOT_COMPARABLE` | 경쟁 비교가 불완전하다. `competitionGap`, `lgOpportunity.score`, `overall.score`는 `null`이고 사유는 적재 데이터 `status_reason` 및 `internalChecks.competitorComparison`에 보존한다. |

- 모든 점수에서 `0.00`은 실제 측정값이며 `null`과 다르다.
- `historicalCagr`은 M의 직접 입력이 아니므로 `null`일 수 있다. `null`이면 `historicalCagrNote`는 빈 문자열이 아니어야 한다.
- E5는 고객 근거 5축 평균, M은 파이프라인의 시장 점수, F는 fit 3개 평균, O는 `F × competitionGap / 100`, Overall은 `mean(E5, M, O)`이다. 중간값은 반올림하지 않고 최종 저장값만 소수 둘째 자리다. `formulaVersion`으로 산식 변경을 구분한다.

## 오류

| HTTP | 코드 | 조건 |
|---|---|---|
| 401 | `AUTH_002` | 인증 토큰이 없거나 유효하지 않음 |
| 404 | `BLOCK_001` | 요청 Block이 없음 |
| 400 | `COMMON_001` | 목록 page·size가 유효 범위를 벗어남 |

## 완료 조건

- [ ] 상세 응답 최상위에 `id`, `name`, `businessType`, `keywords`, `overall`, `customerEvidence`, `market`, `lgOpportunity`가 있다.
- [ ] PENDING, PARTIAL, READY, NOT_COMPARABLE, 실제 0, historical CAGR 없음이 서로 구분된다.
- [ ] 목록의 기존 `block_analysis.overall_score` 계약은 유지되고 새 상세 Overall과 분리된다.
- [ ] 원문 근거 URL·날짜·제목·요약, 시장 출처·시계열이 DB에서 API까지 보존된다.
- [ ] 상세 성공은 기존 recent view upsert 부수효과를 보존한다.

## 관련 문서

- `docs/specs/persistence-erd.md`
- `docs/decisions/001-python-collection-analysis-ownership.md`
