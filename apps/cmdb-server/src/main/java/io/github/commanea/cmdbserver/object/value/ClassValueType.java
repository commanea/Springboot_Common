package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 다른 클래스의 객체. 새로 연결할 때는 대상을 볼 권한이 있어야 한다. */
@Component
class ClassValueType implements ValueType {

    private final ReferenceMapper referenceMapper;
    private final AccessGuard accessGuard;

    ClassValueType(ReferenceMapper referenceMapper, AccessGuard accessGuard) {
        this.referenceMapper = referenceMapper;
        this.accessGuard = accessGuard;
    }

    @Override
    public DataType dataType() {
        return DataType.CLASS;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.REFERENCE;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        String targetId = JsonText.require(node);
        if (!context.linked().contains(targetId)) {
            // 대상이 없는 것과 권한이 없는 것을 구분해 알리지 않는다.
            referenceMapper.findClassId(targetId).map(context.catalog()::byId)
                    .filter(target -> isAllowed(target, field, context))
                    .orElseThrow(() -> new InvalidValueException("선택할 수 없는 대상입니다."));
        }
        return StoredValue.ofReference(targetId);
    }

    @Override
    public Object write(ValueRow row) {
        return new ReferenceView(row.refObjectId(), row.refName(), row.refClassCode());
    }

    @Override
    public Object operand(String text) {
        return text;
    }

    private boolean isAllowed(CiClass target, ClassField field, ValueContext context) {
        return context.catalog().isA(target, field.refClassCode()) && accessGuard.can(target, Action.READ);
    }
}
