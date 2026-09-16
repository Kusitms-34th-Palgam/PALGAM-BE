-- 저장 맵의 좌표 스냅샷이 어느 산식에서 나왔는지 남긴다.
--
-- 3C 좌표는 질의·비교군·정규화 상한이 바뀔 때마다 formula_version이 올라가고, 서로 다른
-- 버전의 좌표를 같은 지도에서 비교하지 않는다. 버전을 남기지 않은 스냅샷은 재현도 검증도
-- 되지 않는다. See docs/specs/positioning-maps-api.md.
--
-- 기존 행이 없으므로 NULL 허용으로 추가한다.

ALTER TABLE positioning_map
    ADD COLUMN coordinate_formula_version VARCHAR(100);
