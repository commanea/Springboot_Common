package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 일시. 시간대가 있는 ISO 8601 값을 받아 UTC로 저장한다. */
@Component
class DateTimeValueType implements ValueType {

    @Override
    public DataType dataType() {
        return DataType.DATETIME;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.TIME;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        return StoredValue.ofTime(parse(JsonText.require(node)));
    }

    @Override
    public Object write(ValueRow row) {
        return row.timeValue().toString();
    }

    @Override
    public Object operand(String text) {
        return parse(text);
    }

    private static Instant parse(String text) {
        try {
            OffsetDateTime time = OffsetDateTime.parse(text).withOffsetSameInstant(ZoneOffset.UTC);
            if (time.getYear() >= 1 && time.getYear() <= 9999) {
                return time.toInstant();
            }
        } catch (DateTimeException e) {
            // 아래에서 같은 문구로 알린다.
        }
        throw new InvalidValueException("일시를 확인해 주세요. 예: 2027-01-31T09:00:00Z");
    }
}
