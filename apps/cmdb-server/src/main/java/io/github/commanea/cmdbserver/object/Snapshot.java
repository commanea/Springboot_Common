package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;

/** 변경 이력에 남은 값을 다시 등록할 수 있는 요청으로 바꾼다. */
final class Snapshot {

    private static final String ID = "id";

    private final Map<String, JsonNode> request = new LinkedHashMap<>();
    private int lostFiles;

    /**
     * 이력의 값을 읽는다.
     *
     * @param values       이력의 값
     * @param fields       지금의 항목. 없어진 항목의 값은 버린다
     * @param isFileUsable 파일이 아직 남아 있는지 확인하는 조건
     */
    Snapshot(JsonNode values, List<ClassField> fields, Predicate<String> isFileUsable) {
        for (ClassField field : fields) {
            JsonNode value = values.get(field.code());
            if (value == null || value.isNull()) {
                continue;
            }
            List<JsonNode> items = new ArrayList<>();
            for (JsonNode item : value.isArray() ? value.valueStream().toList() : List.of(value)) {
                // 참조와 파일은 이름까지 남아 있으므로 ID만 꺼낸다.
                JsonNode plain = item.isObject() ? item.get(ID) : item;
                if (field.dataType() == DataType.FILE && !isFileUsable.test(plain.stringValue())) {
                    lostFiles++;
                } else {
                    items.add(plain);
                }
            }
            if (!items.isEmpty()) {
                request.put(field.code(), field.multiple() ? array(items) : items.get(0));
            }
        }
    }

    Map<String, JsonNode> toRequest() {
        return request;
    }

    int lostFiles() {
        return lostFiles;
    }

    private static ArrayNode array(List<JsonNode> items) {
        return JsonNodeFactory.instance.arrayNode().addAll(items);
    }
}
