package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.FieldError;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/** 제한한 항목의 값을 권한이 없는 사람에게 감추고, 고치지 못하게 한다. */
@Component
public class FieldGuard {

    private final ClassCatalogLoader catalogLoader;
    private final AccessGuard accessGuard;

    FieldGuard(ClassCatalogLoader catalogLoader, AccessGuard accessGuard) {
        this.catalogLoader = catalogLoader;
        this.accessGuard = accessGuard;
    }

    /**
     * 값을 볼 수 있는 항목인지 확인한다.
     *
     * @param field 항목
     * @return 볼 수 있으면 {@code true}
     */
    public boolean isReadable(ClassField field) {
        return accessGuard.can(field, Action.READ);
    }

    /**
     * 볼 수 없는 항목을 모두 찾는다.
     *
     * @return 항목 ID
     */
    public Set<String> hiddenFieldIds() {
        ClassCatalog catalog = catalogLoader.load();
        return catalog.all().stream().flatMap(ciClass -> catalog.fields(ciClass).stream())
                .filter(field -> !isReadable(field)).map(ClassField::id).collect(Collectors.toSet());
    }

    /**
     * 볼 수 없는 항목의 값을 뺀다.
     *
     * @param object 객체
     * @return 볼 수 있는 값만 있는 객체
     */
    ObjectView mask(ObjectView object) {
        return mask(List.of(object)).get(0);
    }

    /**
     * 볼 수 없는 항목의 값을 뺀다.
     *
     * @param objects 객체
     * @return 볼 수 있는 값만 있는 객체
     */
    List<ObjectView> mask(List<ObjectView> objects) {
        ClassCatalog catalog = catalogLoader.load();
        Map<String, Set<String>> hidden = objects.stream().map(ObjectView::classCode).distinct()
                .collect(Collectors.toMap(code -> code, code -> hiddenCodes(catalog, code)));
        return objects.stream().map(object -> without(object, hidden.get(object.classCode()))).toList();
    }

    /**
     * 이력에서 볼 수 있는 항목의 값만 남긴다. 지금은 없는 항목은 제한했던 것인지 알 수 없으므로 함께 뺀다.
     *
     * @param classCode 클래스 코드
     * @param history   이력
     * @return 볼 수 있는 값만 있는 이력
     */
    ObjectHistory mask(String classCode, ObjectHistory history) {
        ClassCatalog catalog = catalogLoader.load();
        Set<String> readable = catalog.fields(catalog.require(classCode)).stream().filter(this::isReadable)
                .map(ClassField::code).collect(Collectors.toSet());
        JsonNode values = history.values().deepCopy();
        if (values instanceof ObjectNode node) {
            node.retain(readable);
        }
        return new ObjectHistory(history.id(), history.action(), history.version(), history.changedAt(),
                history.changedByName(), values);
    }

    /**
     * 고칠 수 없는 항목이 요청에 있으면 거부한다.
     *
     * @param classCode 클래스 코드
     * @param codes     요청에 있는 항목
     */
    void requireWritable(String classCode, Collection<String> codes) {
        ClassCatalog catalog = catalogLoader.load();
        List<FieldError> errors = catalog.fields(catalog.require(classCode)).stream()
                .filter(field -> codes.contains(field.code()) && !accessGuard.can(field, Action.UPDATE))
                .map(field -> new FieldError(field.code(), "고칠 권한이 없는 항목입니다.")).toList();
        if (!errors.isEmpty()) {
            throw ApiException.invalid(errors);
        }
    }

    private Set<String> hiddenCodes(ClassCatalog catalog, String classCode) {
        return catalog.fields(catalog.require(classCode)).stream().filter(field -> !isReadable(field))
                .map(ClassField::code).collect(Collectors.toSet());
    }

    private static ObjectView without(ObjectView object, Set<String> hidden) {
        if (hidden.isEmpty()) {
            return object;
        }
        Map<String, Object> values = new LinkedHashMap<>(object.values());
        values.keySet().removeAll(hidden);
        return new ObjectView(object.id(), object.classCode(), object.className(), object.name(), object.version(),
                object.createdAt(), object.createdById(), object.createdByName(), object.updatedAt(),
                object.updatedByName(), values);
    }
}
