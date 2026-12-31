package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 한 줄 텍스트. 앞뒤 공백은 지운다. */
@Component
class TextValueType implements ValueType {

    @Override
    public DataType dataType() {
        return DataType.TEXT;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.TEXT;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        String text = JsonText.require(node).strip();
        JsonText.check(text, field.maxLength());
        if (field.pattern() != null && !RegexMatcher.matches(field.pattern(), text)) {
            throw new InvalidValueException("정해진 형식에 맞지 않습니다.");
        }
        return StoredValue.ofText(text);
    }

    @Override
    public Object write(ValueRow row) {
        return row.textValue();
    }

    @Override
    public Object operand(String text) {
        return text;
    }
}
