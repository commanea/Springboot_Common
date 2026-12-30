package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 속성과 클래스의 테스트. */
class SchemaApiTests extends ApiTestSupport {

    private String admin;

    @BeforeEach
    void setUp() {
        admin = adminToken();
    }

    @Test
    void 속성을_만들고_고치고_지운다() {
        String code = unique("attr");
        Map<String, Object> body = new HashMap<>(Map.of("code", code, "name", "금액", "dataType", "NUMBER",
                "minValue", 0, "maxValue", 100.5, "pattern", "무시"));
        JsonNode created = post("/attributes", admin, body).expect(201);
        assertThat(created.get("pattern").isNull()).isTrue();
        String path = "/attributes/" + created.get("id").stringValue();

        body.put("name", "가격");
        assertThat(put(path, admin, body).expect(200).get("name").stringValue()).isEqualTo("가격");
        assertThat(put(path, admin, body).expect(409).get("code").stringValue()).isEqualTo("VERSION_CONFLICT");
        assertThat(get("/attributes?keyword=" + code.toUpperCase(), admin).expect(200).get("total").intValue())
                .isOne();

        body.put("version", 1);
        body.put("dataType", "TEXT");
        assertThat(put(path, admin, body).errorFields()).containsExactly("dataType");
        delete(path + "?version=1", admin).expect(204);
        get(path, admin).expect(404);
    }

    @Test
    void 잘못된_속성을_거부한다() {
        assertThat(attributeErrors(Map.of("code", "1bad", "name", "", "dataType", "TEXT")))
                .containsExactlyInAnyOrder("code", "name");
        String code = unique("attr");
        assertThat(attributeErrors(Map.of("code", code, "name", "n", "dataType", "CLASS")))
                .containsExactly("refClassCode");
        assertThat(attributeErrors(Map.of("code", code, "name", "n", "dataType", "CODE")))
                .containsExactly("codeGroup");
        assertThat(attributeErrors(Map.of("code", code, "name", "n", "dataType", "TEXT", "pattern", "[")))
                .containsExactly("pattern");
        assertThat(attributeErrors(Map.of("code", code, "name", "n", "dataType", "TEXT", "maxLength", 1001)))
                .containsExactly("maxLength");
        assertThat(attributeErrors(Map.of("code", code, "name", "n", "dataType", "NUMBER",
                "minValue", 2, "maxValue", 1))).containsExactly("maxValue");
        assertThat(attributeErrors(Map.of("code", "text", "name", "n", "dataType", "TEXT"))).containsExactly("code");
        post("/attributes", admin, Map.of("code", code, "name", "n", "dataType", "WRONG")).expect(400);
    }

    @Test
    void 같은_속성에_다른_이름을_붙여_여러_항목을_만든다() {
        String text = attributeId(admin, "text");
        String code = createClass(admin, null, titleField(admin), field("maker", text), field("model", text));
        JsonNode fields = get("/classes/" + code, admin).expect(200).get("fields");
        assertThat(fields.findValuesAsString("code")).containsExactly("name", "maker", "model");
        delete("/attributes/" + text + "?version=0", admin).expect(409);
    }

    @Test
    void 하위_클래스는_항목을_물려받고_같은_코드를_쓰지_못한다() {
        String text = attributeId(admin, "text");
        String parent = createClass(admin, null, titleField(admin), field("maker", text));
        String child = createClass(admin, parent, field("cpu", text));
        assertThat(get("/classes/" + child, admin).expect(200).get("fields").findValuesAsString("code"))
                .containsExactly("name", "maker", "cpu");

        assertThat(post("/classes", admin, classBody(unique("Class"), parent, List.of(field("maker", text))))
                .errorFields()).containsExactly("fields");
        assertThat(post("/classes", admin, classBody(unique("Class"), parent, List.of(titleField(admin))))
                .errorFields()).containsExactly("fields");
        List<Map<String, Object>> changed = existingFields(parent);
        changed.add(field("cpu", text));
        assertThat(put("/classes/" + parent, admin, classBody(parent, null, changed)).errorFields())
                .containsExactly("fields");
        delete("/classes/" + parent + "?version=0", admin).expect(409);
        delete("/classes/" + child + "?version=0", admin).expect(204);
        delete("/classes/" + parent + "?version=0", admin).expect(204);
    }

    @Test
    void 대표_항목이_없거나_둘이면_거부한다() {
        String text = attributeId(admin, "text");
        assertThat(post("/classes", admin, classBody(unique("Class"), null, List.of(field("a", text))))
                .errorFields()).containsExactly("fields");
        assertThat(post("/classes", admin, classBody(unique("Class"), null,
                List.of(titleField(admin), field("b", text, "title", "required")))).errorFields())
                .containsExactly("fields");
        assertThat(post("/classes", admin, classBody(unique("Class"), null,
                List.of(titleField(admin), field("b", attributeId(admin, "file"), "unique")))).errorFields())
                .containsExactly("fields[1]");
    }

    @Test
    void 값이_있는_항목은_지우거나_단일로_바꾸지_못한다() {
        String text = attributeId(admin, "text");
        String code = createClass(admin, null, titleField(admin), field("tags", text, "multiple"),
                field("unused", text));
        createObject(admin, code, Map.of("name", "a", "tags", List.of("x", "y"))).expect(201);

        List<Map<String, Object>> withoutTags = existingFields(code);
        withoutTags.remove(1);
        assertThat(put("/classes/" + code, admin, classBody(code, null, withoutTags)).errorFields())
                .containsExactly("fields");
        List<Map<String, Object>> single = existingFields(code);
        single.get(1).put("multiple", false);
        assertThat(put("/classes/" + code, admin, classBody(code, null, single)).errorFields())
                .containsExactly("fields[1]");

        // 값이 없는 항목은 지우고 바로 같은 코드로 다시 만들 수 있다.
        List<Map<String, Object>> replaced = existingFields(code);
        replaced.set(2, field("unused", attributeId(admin, "date")));
        put("/classes/" + code, admin, classBody(code, null, replaced)).expect(200);
    }

    @Test
    void 중복_금지를_켤_때_기존_값을_검사한다() {
        String text = attributeId(admin, "text");
        String code = createClass(admin, null, titleField(admin), field("serial", text));
        createObject(admin, code, Map.of("name", "a", "serial", "S1")).expect(201);
        JsonNode second = createObject(admin, code, Map.of("name", "b", "serial", "S1")).expect(201);

        List<Map<String, Object>> fields = existingFields(code);
        fields.get(1).put("unique", true);
        assertThat(put("/classes/" + code, admin, classBody(code, null, fields)).errorFields())
                .containsExactly("fields[1]");
        updateObject(admin, second, Map.of("serial", "S2")).expect(200);
        put("/classes/" + code, admin, classBody(code, null, fields)).expect(200);
        assertThat(createObject(admin, code, Map.of("name", "c", "serial", "S1")).errorFields())
                .containsExactly("serial");
    }

    @Test
    void 시스템_클래스는_지우거나_상속하지_못하고_항목만_더할_수_있다() {
        delete("/classes/Department?version=1", admin).expect(409);
        assertThat(post("/classes", admin, classBody(unique("Class"), "User", List.of())).errorFields())
                .containsExactly("parentCode");
        JsonNode codeClass = get("/classes/Code", admin).expect(200);
        List<Map<String, Object>> fields = existingFields("Code");
        fields.remove(3);
        Map<String, Object> body = classBody("Code", null, fields);
        body.put("version", codeClass.get("definition").get("version").intValue());
        assertThat(put("/classes/Code", admin, body).errorFields()).containsExactly("fields");

        fields = existingFields("Code");
        fields.add(field(unique("extra"), attributeId(admin, "text")));
        body.put("fields", fields);
        put("/classes/Code", admin, body).expect(200);
    }

    private List<String> attributeErrors(Map<String, ?> body) {
        return post("/attributes", admin, body).errorFields();
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> existingFields(String classCode) {
        JsonNode fields = get("/classes/" + classCode, admin).expect(200).get("fields");
        return new java.util.ArrayList<>(fields.valueStream()
                .map(field -> (Map<String, Object>) jsonMapper.convertValue(field, Map.class)).toList());
    }
}
