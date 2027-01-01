package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.FieldError;
import io.github.commanea.cmdbserver.object.value.InvalidValueException;
import io.github.commanea.cmdbserver.object.value.StoredValue;
import io.github.commanea.cmdbserver.object.value.UniqueKeys;
import io.github.commanea.cmdbserver.object.value.ValueContext;
import io.github.commanea.cmdbserver.object.value.ValueType;
import io.github.commanea.cmdbserver.object.value.ValueTypes;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 요청한 값을 항목의 규칙으로 검사하고 저장할 형식으로 바꾼다. */
@Component
class ObjectValidator {

    private static final int MAX_VALUES = 100;

    private final ValueTypes valueTypes;
    private final CiObjectMapper objectMapper;

    ObjectValidator(ValueTypes valueTypes, CiObjectMapper objectMapper) {
        this.valueTypes = valueTypes;
        this.objectMapper = objectMapper;
    }

    /**
     * 모든 항목을 검사하고, 틀린 항목이 있으면 한꺼번에 알린다.
     *
     * @param fields  클래스의 모든 항목
     * @param request 항목 코드별 요청 값
     * @param before  지금 저장된 값. 등록이면 비어 있다
     * @param context 검사에 필요한 정보
     * @return 요청한 항목의 저장할 값. 지우는 항목은 빈 목록이다
     */
    Map<String, List<StoredValue>> validate(List<ClassField> fields, Map<String, JsonNode> request,
            Map<String, List<StoredValue>> before, ValueContext context) {
        List<FieldError> errors = new ArrayList<>();
        for (String code : request.keySet()) {
            if (fields.stream().noneMatch(field -> field.code().equals(code))) {
                errors.add(new FieldError(code, "개체유형에 없는 항목입니다."));
            }
        }
        Map<String, List<StoredValue>> result = new LinkedHashMap<>();
        for (ClassField field : fields) {
            try {
                if (request.containsKey(field.code())) {
                    result.put(field.code(), read(field, request.get(field.code()), context));
                }
                List<StoredValue> values = result.getOrDefault(field.code(),
                        before.getOrDefault(field.code(), List.of()));
                if (field.required() && values.isEmpty()) {
                    throw new InvalidValueException("필수 항목입니다.");
                }
            } catch (InvalidValueException e) {
                errors.add(new FieldError(field.code(), e.getMessage()));
            }
        }
        if (!errors.isEmpty()) {
            throw ApiException.invalid(errors);
        }
        return result;
    }

    private List<StoredValue> read(ClassField field, JsonNode node, ValueContext context) {
        List<JsonNode> nodes = nodes(field, node);
        ValueType type = valueTypes.of(field.dataType());
        List<StoredValue> values = nodes.stream().map(item -> type.read(item, field, context)).toList();
        if (field.dataType().isReference() && new HashSet<>(values).size() != values.size()) {
            throw new InvalidValueException("같은 대상을 두 번 고를 수 없습니다.");
        }
        if (field.unique() && !values.isEmpty()) {
            objectMapper.findUniqueOwner(field.id(), UniqueKeys.of(values.get(0)))
                    .filter(owner -> !owner.equals(context.objectId()))
                    .ifPresent(owner -> {
                        throw new InvalidValueException("이미 사용 중인 값입니다.");
                    });
        }
        return values;
    }

    /** 값 하나와 여러 개를 같은 목록으로 바꾼다. 빈 값은 뺀다. */
    private static List<JsonNode> nodes(ClassField field, JsonNode node) {
        List<JsonNode> nodes = new ArrayList<>();
        if (node != null && node.isArray()) {
            if (!field.multiple()) {
                throw new InvalidValueException("값을 하나만 입력해 주세요.");
            }
            node.forEach(nodes::add);
        } else if (node != null) {
            nodes.add(node);
        }
        nodes.removeIf(item -> item.isNull() || item.isString() && item.stringValue().isBlank());
        if (nodes.size() > MAX_VALUES) {
            throw new InvalidValueException("값은 100개까지 넣을 수 있습니다.");
        }
        return nodes;
    }
}
