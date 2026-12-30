package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.object.policy.ReferenceReader;
import io.github.commanea.cmdbserver.object.value.ValueRow;
import io.github.commanea.cmdbserver.object.value.ValueTypes;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 객체를 읽어 응답 형식으로 바꾼다. 권한은 확인하지 않으므로 부르는 쪽에서 확인한다. */
@Component
public class ObjectReader implements ReferenceReader {

    private static final int PAGE_SIZE = 100;

    private final CiObjectMapper objectMapper;
    private final ObjectCriteriaParser criteriaParser;
    private final ValueTypes valueTypes;

    ObjectReader(CiObjectMapper objectMapper, ObjectCriteriaParser criteriaParser, ValueTypes valueTypes) {
        this.objectMapper = objectMapper;
        this.criteriaParser = criteriaParser;
        this.valueTypes = valueTypes;
    }

    /**
     * 클래스에 바로 속한 모든 객체를 읽는다. 메뉴나 코드처럼 수가 적은 클래스에만 쓴다.
     *
     * @param catalog   모든 클래스
     * @param classCode 클래스 코드
     * @param filters   {@code 항목:연산:값} 형식의 조건
     * @param sort      정렬
     * @return 모든 객체
     */
    public List<ObjectView> readAll(ClassCatalog catalog, String classCode, List<String> filters, String sort) {
        CiClass ciClass = catalog.require(classCode);
        List<ObjectView> result = new ArrayList<>();
        List<ObjectRow> rows;
        int page = 0;
        do {
            rows = objectMapper.search(criteriaParser.parse(List.of(ciClass), catalog.fields(ciClass), null, filters,
                    sort, new PageRequest(page++, PAGE_SIZE)));
            result.addAll(toViews(catalog, rows));
        } while (rows.size() == PAGE_SIZE);
        return result;
    }

    @Override
    public List<String> references(String objectId, String fieldCode) {
        return objectMapper.findReferenceIds(objectId, fieldCode);
    }

    /**
     * 값을 함께 읽어 응답 형식으로 바꾼다.
     *
     * @param catalog 모든 클래스
     * @param rows    객체의 기본 정보
     * @return 같은 순서의 응답
     */
    List<ObjectView> toViews(ClassCatalog catalog, List<ObjectRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<String, Map<String, List<ValueRow>>> values = objectMapper
                .findValues(rows.stream().map(ObjectRow::id).toList()).stream()
                .collect(Collectors.groupingBy(ValueRow::objectId, Collectors.groupingBy(ValueRow::fieldId)));
        return rows.stream().map(row -> toView(catalog, row, values.getOrDefault(row.id(), Map.of()))).toList();
    }

    private ObjectView toView(ClassCatalog catalog, ObjectRow row, Map<String, List<ValueRow>> valuesByField) {
        CiClass ciClass = catalog.byId(row.classId());
        Map<String, Object> values = new LinkedHashMap<>();
        for (ClassField field : catalog.fields(ciClass)) {
            List<Object> written = valuesByField.getOrDefault(field.id(), List.of()).stream()
                    .map(valueTypes.of(field.dataType())::write).toList();
            if (!written.isEmpty()) {
                values.put(field.code(), field.multiple() ? written : written.get(0));
            }
        }
        return new ObjectView(row.id(), ciClass.code(), ciClass.name(), row.name(), row.version(), row.createdAt(),
                row.createdById(), row.createdByName(), row.updatedAt(), row.updatedByName(), values);
    }
}
