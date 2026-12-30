package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 숫자. 자바스크립트가 정확히 다룰 수 있는 유효 숫자 15자리까지 받는다. */
@Component
class NumberValueType implements ValueType {

    private static final int MAX_PRECISION = 15;
    private static final int MAX_SCALE = 5;
    private static final int MAX_TEXT_LENGTH = 40;

    @Override
    public DataType dataType() {
        return DataType.NUMBER;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.NUMBER;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        BigDecimal number = normalize(node.isNumber() ? node.decimalValue() : parse(JsonText.require(node)));
        if (field.minValue() != null && number.compareTo(field.minValue()) < 0) {
            throw new InvalidValueException(plain(field.minValue()) + " 이상이어야 합니다.");
        }
        if (field.maxValue() != null && number.compareTo(field.maxValue()) > 0) {
            throw new InvalidValueException(plain(field.maxValue()) + " 이하여야 합니다.");
        }
        return StoredValue.ofNumber(number);
    }

    @Override
    public Object write(ValueRow row) {
        return normalize(row.numberValue());
    }

    @Override
    public Object operand(String text) {
        return normalize(parse(text));
    }

    private static BigDecimal parse(String text) {
        try {
            if (text.length() <= MAX_TEXT_LENGTH) {
                return new BigDecimal(text.strip());
            }
        } catch (NumberFormatException e) {
            // 아래에서 같은 문구로 알린다.
        }
        throw new InvalidValueException("숫자를 입력해 주세요.");
    }

    /** 끝의 0을 지운다. 지수가 매우 큰 수를 펼치면 메모리를 모두 쓰므로 자릿수를 먼저 검사한다. */
    private static BigDecimal normalize(BigDecimal number) {
        BigDecimal stripped = number.stripTrailingZeros();
        long integerDigits = (long) stripped.precision() - stripped.scale();
        if (stripped.precision() > MAX_PRECISION || integerDigits > MAX_PRECISION || stripped.scale() > MAX_SCALE) {
            throw new InvalidValueException("소수점 아래 5자리, 전체 15자리까지 입력할 수 있습니다.");
        }
        return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
    }

    private static String plain(BigDecimal number) {
        return number.stripTrailingZeros().toPlainString();
    }
}
