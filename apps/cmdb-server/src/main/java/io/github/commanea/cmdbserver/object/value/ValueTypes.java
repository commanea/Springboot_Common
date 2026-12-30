package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.DataType;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 자료형에 맞는 {@link ValueType}을 찾는다. */
@Component
public class ValueTypes {

    private final Map<DataType, ValueType> types = new EnumMap<>(DataType.class);

    ValueTypes(List<ValueType> valueTypes) {
        valueTypes.forEach(type -> types.put(type.dataType(), type));
        for (DataType dataType : DataType.values()) {
            if (!types.containsKey(dataType)) {
                throw new IllegalStateException("자료형의 구현이 없습니다: " + dataType);
            }
        }
    }

    /**
     * 자료형의 구현을 찾는다.
     *
     * @param dataType 자료형
     * @return 구현
     */
    public ValueType of(DataType dataType) {
        return types.get(dataType);
    }
}
