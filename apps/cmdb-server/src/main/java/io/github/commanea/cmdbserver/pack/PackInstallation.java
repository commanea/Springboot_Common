package io.github.commanea.cmdbserver.pack;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.object.ObjectService;
import io.github.commanea.cmdbserver.pack.PackDefinition.CodeGroup;
import io.github.commanea.cmdbserver.pack.PackDefinition.CodeValue;
import io.github.commanea.cmdbserver.pack.PackDefinition.PackClass;
import io.github.commanea.cmdbserver.pack.PackDefinition.PackField;
import io.github.commanea.cmdbserver.schema.Attribute;
import io.github.commanea.cmdbserver.schema.AttributeRequest;
import io.github.commanea.cmdbserver.schema.AttributeService;
import io.github.commanea.cmdbserver.schema.ClassRequest;
import io.github.commanea.cmdbserver.schema.ClassRequest.FieldRequest;
import io.github.commanea.cmdbserver.schema.ClassResponse;
import io.github.commanea.cmdbserver.schema.ClassService;
import io.github.commanea.cmdbserver.schema.DataType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 기본 구성 하나를 설치하는 작업. 참조하는 클래스를 먼저 만들고, 이미 있는 것은 맞는지 확인해 함께 쓴다. */
final class PackInstallation {

    private final PackDefinition pack;
    private final AttributeService attributeService;
    private final ClassService classService;
    private final ObjectService objectService;
    private final JsonMapper jsonMapper;
    private final Map<String, AttributeRequest> attributes;
    private final Map<String, PackClass> classes;
    private final Map<String, String> attributeIds = new HashMap<>();
    private final Set<String> done;

    /**
     * 만든다.
     *
     * @param pack             설치할 구성
     * @param attributeService 속성 서비스
     * @param classService     클래스 서비스
     * @param objectService    객체 서비스
     * @param jsonMapper       JSON 변환기
     * @param existing         이미 있는 클래스의 코드. 만든 클래스를 여기에 더한다
     */
    PackInstallation(PackDefinition pack, AttributeService attributeService, ClassService classService,
            ObjectService objectService, JsonMapper jsonMapper, Set<String> existing) {
        this.pack = pack;
        this.attributeService = attributeService;
        this.classService = classService;
        this.objectService = objectService;
        this.jsonMapper = jsonMapper;
        this.done = existing;
        this.attributes = pack.attributes().stream()
                .collect(Collectors.toMap(AttributeRequest::code, Function.identity()));
        this.classes = pack.classes().stream().collect(Collectors.toMap(PackClass::code, Function.identity()));
    }

    /** 공통 코드, 클래스, 위젯의 순서로 만든다. */
    void run() {
        pack.codeGroups().forEach(this::createCodes);
        List<PackClass> reused = pack.classes().stream().filter(item -> done.contains(item.code())).toList();
        pack.classes().forEach(item -> ensureClass(item.code()));
        reused.forEach(this::checkReusable);
        pack.widgets().forEach(this::createWidget);
    }

    private void createCodes(CodeGroup group) {
        if (exists("CodeGroup", "groupCode:eq:" + group.code())) {
            return;
        }
        String groupId = create("CodeGroup", Map.of("name", group.name(), "groupCode", group.code()));
        int order = 0;
        for (CodeValue code : group.codes()) {
            order += 10;
            create("Code", Map.of("name", code.name(), "codeGroup", groupId, "codeValue", code.value(),
                    "sortOrder", order, "enabled", true));
        }
    }

    private void createWidget(Map<String, Object> widget) {
        if (!exists("Widget", "name:eq:" + widget.get("name"))) {
            Map<String, Object> values = new LinkedHashMap<>(widget);
            values.put("enabled", true);
            create("Widget", values);
        }
    }

    private void ensureClass(String code) {
        PackClass item = classes.get(code);
        if (done.contains(code) || item == null) {
            return;
        }
        if (item.parentCode() != null) {
            ensureClass(item.parentCode());
        }
        // 자신을 가리키는 항목의 속성은 클래스가 있어야 만들 수 있으므로 나중에 더한다.
        List<PackField> first = item.fields().stream().filter(field -> !refersTo(field, code)).toList();
        first.forEach(field -> ensureAttribute(field.attribute()));
        ClassResponse created = classService.create(toRequest(item, first, Map.of(), 0));
        done.add(code);
        if (first.size() < item.fields().size()) {
            item.fields().forEach(field -> ensureAttribute(field.attribute()));
            Map<String, String> fieldIds = created.fields().stream()
                    .filter(field -> field.classCode().equals(code))
                    .collect(Collectors.toMap(field -> field.code(), field -> field.id()));
            classService.update(code, toRequest(item, item.fields(), fieldIds, created.definition().version()));
        }
    }

    private boolean refersTo(PackField field, String classCode) {
        AttributeRequest attribute = attributes.get(field.attribute());
        return attribute != null && classCode.equals(attribute.refClassCode());
    }

    private void ensureAttribute(String code) {
        if (attributeIds.containsKey(code)) {
            return;
        }
        AttributeRequest request = attributes.get(code);
        Attribute attribute = attributeService.findByCode(code).orElse(null);
        if (attribute == null) {
            if (request == null) {
                throw ApiException.conflict("기본 구성에 필요한 속성이 없습니다: " + code);
            }
            if (request.dataType() == DataType.CLASS) {
                ensureClass(request.refClassCode());
                // 자신을 가리키는 클래스이면 클래스를 만들면서 이 속성도 만들었다.
                if (attributeIds.containsKey(code)) {
                    return;
                }
            }
            attribute = attributeService.create(request);
        } else if (request != null && !isSame(attribute, request)) {
            throw ApiException.conflict("자료형이 다른 속성이 이미 있습니다: " + code);
        }
        attributeIds.put(code, attribute.id());
    }

    private static boolean isSame(Attribute attribute, AttributeRequest request) {
        return attribute.dataType() == request.dataType()
                && Objects.equals(attribute.refClassCode(), request.refClassCode())
                && Objects.equals(attribute.codeGroup(), request.codeGroup());
    }

    /** 이미 있던 클래스에 이 구성이 쓰는 항목이 모두 있는지 확인한다. */
    private void checkReusable(PackClass item) {
        Map<String, String> existing = classService.get(item.code()).fields().stream()
                .collect(Collectors.toMap(field -> field.code(), field -> field.attributeId()));
        for (PackField field : item.fields()) {
            ensureAttribute(field.attribute());
            if (!attributeIds.get(field.attribute()).equals(existing.get(field.code()))) {
                throw ApiException.conflict("항목이 다른 개체유형이 이미 있습니다: " + item.code() + "." + field.code());
            }
        }
    }

    private ClassRequest toRequest(PackClass item, List<PackField> fields, Map<String, String> fieldIds,
            int version) {
        List<FieldRequest> requests = new ArrayList<>();
        for (PackField field : fields) {
            requests.add(new FieldRequest(fieldIds.get(field.code()), field.code(), field.name(),
                    attributeIds.get(field.attribute()), field.title(), field.required(), field.unique(),
                    field.multiple(), field.searchable(), field.listed(), false));
        }
        return new ClassRequest(item.code(), item.name(), item.description(), item.icon(), item.parentCode(),
                item.abstractClass(), item.sortOrder(), false, requests, version);
    }

    private boolean exists(String classCode, String filter) {
        return !objectService.all(classCode, List.of(filter), "createdAt").isEmpty();
    }

    private String create(String classCode, Map<String, Object> values) {
        Map<String, JsonNode> nodes = new LinkedHashMap<>();
        values.forEach((code, value) -> nodes.put(code, jsonMapper.valueToTree(value)));
        return objectService.create(classCode, nodes).id();
    }
}
