package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 여러 줄 텍스트. 저장한 그대로 돌려주므로 화면은 HTML로 해석하지 않아야 한다. */
@Component
class LongTextValueType implements ValueType {

    @Override
    public DataType dataType() {
        return DataType.LONG_TEXT;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.LONG;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        String text = JsonText.require(node);
        JsonText.check(text, field.maxLength());
        return StoredValue.ofLongText(text);
    }

    @Override
    public Object write(ValueRow row) {
        return row.longValue();
    }

    @Override
    public Object operand(String text) {
        return text;
    }
}
