package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.object.value.UniqueKeys;
import io.github.commanea.cmdbserver.object.value.ValueRow;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.UniqueValueIndex;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 저장된 객체의 값으로 중복 금지 색인을 만든다. */
@Component
class StoredUniqueValueIndex implements UniqueValueIndex {

    private final CiObjectMapper objectMapper;

    StoredUniqueValueIndex(CiObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public boolean rebuild(ClassField field) {
        clear(field.id());
        Set<String> hashes = new HashSet<>();
        for (ValueRow row : objectMapper.findValuesOfField(field.id())) {
            String hash = UniqueKeys.of(row.toStored());
            if (!hashes.add(hash)) {
                return false;
            }
            objectMapper.insertUnique(field.id(), hash, row.objectId());
        }
        return true;
    }

    @Override
    public void clear(String fieldId) {
        objectMapper.deleteUniqueOfField(fieldId);
    }
}
