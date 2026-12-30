package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.common.LikePattern;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.object.ObjectCriteria.Condition;
import io.github.commanea.cmdbserver.object.ObjectCriteria.Operator;
import io.github.commanea.cmdbserver.object.ObjectCriteria.Sort;
import io.github.commanea.cmdbserver.object.ObjectCriteria.SortKey;
import io.github.commanea.cmdbserver.object.value.InvalidValueException;
import io.github.commanea.cmdbserver.object.value.ValueColumn;
import io.github.commanea.cmdbserver.object.value.ValueType;
import io.github.commanea.cmdbserver.object.value.ValueTypes;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.List;
import org.springframework.stereotype.Component;

/** 주소에 적은 검색 조건을 항목의 자료형에 맞게 해석한다. */
@Component
class ObjectCriteriaParser {

    private static final int MAX_FILTERS = 10;

    private final ValueTypes valueTypes;

    ObjectCriteriaParser(ValueTypes valueTypes) {
        this.valueTypes = valueTypes;
    }

    /**
     * 조건을 해석한다.
     *
     * @param classes 조회할 클래스
     * @param fields  조건에 쓸 수 있는 항목
     * @param keyword 검색어
     * @param filters {@code 항목:연산:값}
     * @param sort    {@code 항목} 또는 {@code 항목,desc}
     * @param page    페이지 조건
     * @return 해석한 조건
     */
    ObjectCriteria parse(List<CiClass> classes, List<ClassField> fields, String keyword, List<String> filters,
            String sort, PageRequest page) {
        if (filters.size() > MAX_FILTERS) {
            throw ApiException.invalid("filter", "조건은 10개까지 쓸 수 있습니다.");
        }
        // 제목 항목의 값은 객체의 이름과 같고 이름은 항상 찾으므로 두 번 찾지 않는다.
        List<String> keywordFields = fields.stream().filter(field -> field.searchable() && !field.title())
                .map(ClassField::id).toList();
        List<Condition> conditions = filters.stream().map(filter -> condition(fields, filter)).toList();
        return new ObjectCriteria(classes.stream().map(CiClass::id).toList(), LikePattern.contains(keyword),
                keywordFields, conditions, sort(fields, sort), page.offset(), page.size());
    }

    private Condition condition(List<ClassField> fields, String filter) {
        String[] parts = filter.split(":", 3);
        if (parts.length < 3 || parts[2].isBlank()) {
            throw ApiException.invalid("filter", "조건은 '항목:연산:값'으로 적어 주세요.");
        }
        ClassField field = field(fields, parts[0], "filter");
        ValueType type = valueTypes.of(field.dataType());
        Operator operator = switch (parts[1]) {
            case "eq" -> Operator.EQ;
            case "contains" -> Operator.CONTAINS;
            case "gte" -> Operator.GTE;
            case "lte" -> Operator.LTE;
            default -> throw ApiException.invalid("filter", "알 수 없는 연산입니다: " + parts[1]);
        };
        if (!isSupported(type.column(), operator)) {
            throw ApiException.invalid("filter", field.name() + " 항목에는 쓸 수 없는 연산입니다.");
        }
        try {
            Object operand = operator == Operator.CONTAINS
                    ? LikePattern.contains(parts[2]) : type.operand(parts[2]);
            return new Condition(field.id(), type.column(), operator, operand);
        } catch (InvalidValueException e) {
            throw ApiException.invalid("filter", field.name() + ": " + e.getMessage());
        }
    }

    private static boolean isSupported(ValueColumn column, Operator operator) {
        return switch (column) {
            case TEXT -> operator == Operator.EQ || operator == Operator.CONTAINS;
            case LONG -> operator == Operator.CONTAINS;
            case NUMBER, TIME -> operator != Operator.CONTAINS;
            case REFERENCE -> operator == Operator.EQ;
            case FILE -> false;
        };
    }

    private Sort sort(List<ClassField> fields, String sort) {
        if (sort == null || sort.isBlank()) {
            return new Sort(SortKey.UPDATED_AT, null, null, true);
        }
        String[] parts = sort.split(",", 2);
        boolean descending = parts.length == 2 && parts[1].equals("desc");
        return switch (parts[0]) {
            case "name" -> new Sort(SortKey.NAME, null, null, descending);
            case "createdAt" -> new Sort(SortKey.CREATED_AT, null, null, descending);
            case "updatedAt" -> new Sort(SortKey.UPDATED_AT, null, null, descending);
            default -> {
                ClassField field = field(fields, parts[0], "sort");
                ValueColumn column = valueTypes.of(field.dataType()).column();
                if (field.multiple() || column == ValueColumn.LONG || column == ValueColumn.FILE) {
                    throw ApiException.invalid("sort", field.name() + " 항목으로는 정렬할 수 없습니다.");
                }
                yield new Sort(SortKey.FIELD, field.id(), column, descending);
            }
        };
    }

    private static ClassField field(List<ClassField> fields, String code, String parameter) {
        return fields.stream().filter(field -> field.code().equals(code)).findFirst()
                .orElseThrow(() -> ApiException.invalid(parameter, "알 수 없는 항목입니다: " + code));
    }
}
