package com.palgam.application.block;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;

/**
 * JSONB 컬럼 값을 응답에 실을 수 있는 형태로 바꾼다.
 *
 * <p>엔티티는 Jackson 2의 {@link JsonNode}로 JSONB를 담지만, HTTP 응답 직렬화는 다른
 * Jackson 구현이 담당한다. {@code JsonNode}를 그대로 반환하면 직렬화기가 이를 일반 POJO로
 * 보고 {@code isArray}, {@code isNull} 같은 내부 판별 메서드를 필드로 펼쳐 쓴다. 실제로
 * {@code whyTrending}이 {@code {"array": true, "bigDecimal": false, ...}}로 나갔다.
 *
 * <p>그래서 Map/List/원시값으로 한 번 풀어 넘긴다. 키를 명시한 DTO로 다시 조립하지 않는 이유는
 * 파이프라인이 저장한 원형을 보존하기 위해서다. 합의와 다른 키가 오면 드러나야 하고,
 * 중간에서 재조립하면 그런 값이 조용히 사라진다.
 */
public final class JsonNodes {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonNodes() {
    }

    /** {@code null}과 JSON {@code null}은 모두 {@code null}로 돌려준다. */
    public static Object toPlainValue(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        return MAPPER.convertValue(node, Object.class);
    }

    /**
     * JSONB 문자열 배열을 {@code List<String>}으로 바꾼다. 배열이 아니면 빈 목록으로 본다.
     *
     * <p>{@code keywords}처럼 배열이 계약인 필드를 읽는 쪽마다 같은 변환을 다시 쓰지 않도록
     * 여기에 둔다.</p>
     */
    public static List<String> toStringList(JsonNode node) {
        if (node == null || !node.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>(node.size());
        node.forEach(element -> values.add(element.asText()));
        return values;
    }
}
