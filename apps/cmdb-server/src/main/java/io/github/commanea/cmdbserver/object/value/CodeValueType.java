package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 공통 코드. 정해진 그룹의 사용 중인 코드만 고를 수 있다. */
@Component
class CodeValueType implements ValueType {

    private final ReferenceMapper referenceMapper;

    CodeValueType(ReferenceMapper referenceMapper) {
        this.referenceMapper = referenceMapper;
    }

    @Override
    public DataType dataType() {
        return DataType.CODE;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.REFERENCE;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        String codeId = JsonText.require(node);
        if (!context.linked().contains(codeId) && referenceMapper.countActiveCode(codeId, field.codeGroup()) == 0) {
            throw new InvalidValueException("선택할 수 없는 코드입니다.");
        }
        return StoredValue.ofReference(codeId);
    }

    @Override
    public Object write(ValueRow row) {
        return new ReferenceView(row.refObjectId(), row.refName(), row.refClassCode());
    }

    @Override
    public Object operand(String text) {
        return text;
    }
}
