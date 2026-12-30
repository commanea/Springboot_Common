package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 날짜. UTC 자정으로 저장하고 날짜로 돌려주므로 시간대에 따라 바뀌지 않는다. */
@Component
class DateValueType implements ValueType {

    @Override
    public DataType dataType() {
        return DataType.DATE;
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
        return row.timeValue().atZone(ZoneOffset.UTC).toLocalDate().toString();
    }

    @Override
    public Object operand(String text) {
        return parse(text);
    }

    private static Instant parse(String text) {
        try {
            LocalDate date = LocalDate.parse(text);
            if (date.getYear() >= 1 && date.getYear() <= 9999) {
                return date.atStartOfDay(ZoneOffset.UTC).toInstant();
            }
        } catch (DateTimeException e) {
            // 아래에서 같은 문구로 알린다.
        }
        throw new InvalidValueException("날짜를 확인해 주세요. 예: 2027-01-31");
    }
}
