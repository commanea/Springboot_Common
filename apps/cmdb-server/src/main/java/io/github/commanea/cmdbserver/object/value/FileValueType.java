package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.file.FileService;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 파일. 본인이 올리고 아직 다른 객체에 붙지 않은 파일만 붙일 수 있다. */
@Component
class FileValueType implements ValueType {

    private final FileService fileService;

    FileValueType(FileService fileService) {
        this.fileService = fileService;
    }

    @Override
    public DataType dataType() {
        return DataType.FILE;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.FILE;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        String fileId = JsonText.require(node);
        if (!context.linked().contains(fileId) && !fileService.attach(fileId, context.objectId())) {
            throw new InvalidValueException("붙일 수 없는 파일입니다. 다시 올려 주세요.");
        }
        return StoredValue.ofFile(fileId);
    }

    @Override
    public Object write(ValueRow row) {
        return new FileView(row.fileId(), row.fileName(), row.fileType(), row.fileSize());
    }

    @Override
    public Object operand(String text) {
        return text;
    }
}
