package io.github.commanea.cmdbserver.excel;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.FieldError;
import io.github.commanea.cmdbserver.excel.ImportResult.RowError;
import io.github.commanea.cmdbserver.object.ObjectRequest;
import io.github.commanea.cmdbserver.object.ObjectService;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.value.InvalidValueException;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.Row;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 시트 하나를 가져오는 작업. 틀린 행이 있어도 끝까지 검사해 한꺼번에 알린다. */
final class ExcelImport {

    private static final int MAX_ERRORS = 100;

    private final ObjectService objectService;
    private final JsonMapper jsonMapper;
    private final ClassCatalog catalog;
    private final CiClass ciClass;
    private final ExcelColumns columns;
    private final ReferenceLabels labels;
    private final ExcelValues values;
    private final Map<Integer, String> special = new HashMap<>();
    private final Map<Integer, ClassField> fields = new LinkedHashMap<>();
    private final List<RowError> errors = new ArrayList<>();
    private int created;
    private int updated;
    private int unchanged;

    ExcelImport(ObjectService objectService, JsonMapper jsonMapper, ClassCatalog catalog, CiClass ciClass,
            List<ClassField> readableFields, ReferenceLabels labels, ExcelValues values) {
        this.objectService = objectService;
        this.jsonMapper = jsonMapper;
        this.catalog = catalog;
        this.ciClass = ciClass;
        this.columns = new ExcelColumns(readableFields);
        this.labels = labels;
        this.values = values;
    }

    /**
     * 모든 행을 저장한다. 되돌리는 일은 부르는 쪽에서 한다.
     *
     * @param rows 제목 행이 처음인 행
     * @return 결과. 저장 여부는 부르는 쪽에서 정한다
     */
    ImportResult run(List<Row> rows) {
        readHeader(rows.get(0));
        for (Row row : rows.subList(1, rows.size())) {
            if (!errors.isEmpty() && errors.size() >= MAX_ERRORS) {
                break;
            }
            try {
                save(row);
            } catch (ApiException e) {
                addErrors(row.getRowNum(), e);
            }
        }
        return new ImportResult(false, created, updated, unchanged,
                errors.subList(0, Math.min(errors.size(), MAX_ERRORS)));
    }

    private void readHeader(Row header) {
        Map<String, ClassField> byHeader = columns.byHeader();
        for (Cell cell : header) {
            String title = cell == null ? "" : cell.getText().strip();
            if (title.isEmpty()) {
                continue;
            }
            boolean duplicated = special.containsValue(title)
                    || fields.values().stream().anyMatch(field -> columns.header(field).equals(title));
            if (duplicated) {
                throw ApiException.invalid("file", "제목이 같은 열이 두 개 있습니다: " + title);
            }
            if (byHeader.containsKey(title)) {
                fields.put(cell.getColumnIndex(), byHeader.get(title));
            } else if (List.of(ExcelColumns.ID, ExcelColumns.VERSION, ExcelColumns.CLASS).contains(title)) {
                special.put(cell.getColumnIndex(), title);
            } else if (title.equals(ExcelColumns.OLD_CLASS) && !special.containsValue(ExcelColumns.CLASS)) {
                special.put(cell.getColumnIndex(), ExcelColumns.CLASS);
            } else {
                throw ApiException.invalid("file", "개체유형에 없는 열입니다: " + title);
            }
        }
        if (fields.isEmpty()) {
            throw ApiException.invalid("file", "첫 번째 행에 항목의 이름을 적어 주세요.");
        }
    }

    private void save(Row row) {
        String id = specialText(row, ExcelColumns.ID);
        ObjectView current = id.isEmpty() ? null : find(id);
        Map<String, JsonNode> changes = readChanges(row, current);
        if (changes == null) {
            return;
        }
        if (current == null) {
            objectService.create(targetClass(specialText(row, ExcelColumns.CLASS)), changes);
            created++;
        } else if (changes.isEmpty()) {
            unchanged++;
        } else {
            objectService.update(id, new ObjectRequest(changes, version(specialText(row, ExcelColumns.VERSION))));
            updated++;
        }
    }

    /** 지금 값과 다른 칸만 읽는다. 읽지 못한 칸이 있으면 오류를 남기고 {@code null}을 돌려준다. */
    private Map<String, JsonNode> readChanges(Row row, ObjectView current) {
        Map<String, JsonNode> changes = new LinkedHashMap<>();
        int before = errors.size();
        fields.forEach((column, field) -> {
            if (field.dataType() == DataType.FILE) {
                return;
            }
            try {
                String text = ExcelValues.toText(field, cell(row, column));
                String saved = current == null ? "" : values.toText(field, current.values().get(field.code()));
                if (!text.equals(saved) && !text.equals(ExcelValues.TOO_LONG)) {
                    changes.put(field.code(), jsonMapper.valueToTree(values.toValue(field, text)));
                }
            } catch (InvalidValueException e) {
                errors.add(new RowError(row.getRowNum(), columns.header(field), e.getMessage()));
            }
        });
        return errors.size() > before ? null : changes;
    }

    private ObjectView find(String id) {
        ObjectView object = objectService.get(id);
        if (!catalog.isA(catalog.require(object.classCode()), ciClass.code())) {
            throw ApiException.notFound();
        }
        labels.prepare(List.of(object));
        return object;
    }

    private String targetClass(String name) {
        if (name.isEmpty()) {
            return ciClass.code();
        }
        List<CiClass> found = Stream.concat(Stream.of(ciClass), catalog.withDescendants(ciClass).stream()).distinct()
                .filter(item -> item.name().equals(name) || item.code().equals(name)).toList();
        if (found.size() != 1) {
            throw ApiException.invalid(ExcelColumns.CLASS, "개체유형을 찾을 수 없습니다: " + name);
        }
        return found.get(0).code();
    }

    private static int version(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw ApiException.invalid(ExcelColumns.VERSION, "수정할 때는 내보낸 파일의 버전이 필요합니다.");
        }
    }

    private String specialText(Row row, String title) {
        return special.entrySet().stream().filter(entry -> entry.getValue().equals(title)).findFirst()
                .map(entry -> cell(row, entry.getKey())).map(Cell::getText).map(String::strip).orElse("");
    }

    private static Cell cell(Row row, int column) {
        return column < row.getCellCount() ? row.getCell(column) : null;
    }

    private void addErrors(int row, ApiException e) {
        if (e.errors().isEmpty()) {
            errors.add(new RowError(row, null, e.getMessage()));
        }
        for (FieldError error : e.errors()) {
            String header = columns.headerOf(error.field());
            errors.add(new RowError(row, header == null ? error.field() : header, error.message()));
        }
    }
}
