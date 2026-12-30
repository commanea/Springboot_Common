package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 예/아니오. {@code Y}, {@code N}으로 저장한다. */
@Component
class BooleanValueType implements ValueType {

    @Override
    public DataType dataType() {
        return DataType.BOOLEAN;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.TEXT;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        if (!node.isBoolean()) {
            throw new InvalidValueException("예 또는 아니오를 선택해 주세요.");
        }
        return StoredValue.ofText(node.booleanValue() ? "Y" : "N");
    }

    @Override
    public Object write(ValueRow row) {
        return "Y".equals(row.textValue());
    }

    @Override
    public Object operand(String text) {
        return switch (text) {
            case "true" -> "Y";
            case "false" -> "N";
            default -> throw new InvalidValueException("true 또는 false여야 합니다.");
        };
    }
}
