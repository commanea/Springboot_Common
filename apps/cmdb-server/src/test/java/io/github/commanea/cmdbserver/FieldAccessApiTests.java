package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

/** 제한한 항목이 권한이 없는 사람에게 어디로도 새지 않는지 확인하는 테스트. */
class FieldAccessApiTests extends ApiTestSupport {

    private String admin;
    private String code;
    private Map<String, String> fieldIds;
    private JsonNode object;
    private String target;
    private String file;
    private TestUser hidden;
    private TestUser reader;
    private TestUser writer;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
        String targetClass = createClass(admin, null, titleField(admin));
        String reference = createAttribute(admin, "CLASS", Map.of("refClassCode", targetClass));
        code = createClass(admin, null, titleField(admin), field("open", attributeId(admin, "text"), "searchable"),
                field("salary", attributeId(admin, "number"), "restricted"),
                field("note", attributeId(admin, "text"), "restricted", "searchable"),
                field("link", reference, "restricted"), field("paper", attributeId(admin, "file"), "restricted"));
        fieldIds = get("/classes/" + code, admin).expect(200).get("fields").valueStream()
                .collect(Collectors.toMap(field -> text(field, "code"), field -> text(field, "id")));
        target = id(createObject(admin, targetClass, Map.of("name", "대상")));
        file = id(upload(admin, "a.txt", "비밀"));
        object = createObject(admin, code, Map.of("name", "가", "open", "공개", "salary", 100, "note", "숨은글",
                "link", target, "paper", file)).expect(201);
        String[] base = {"class:" + code + " READ", "class:" + code + " CREATE", "class:" + code + " UPDATE",
                "class:" + targetClass + " READ"};
        hidden = createUser(admin, base);
        reader = createUser(admin, with(base, "field:" + fieldIds.get("salary") + " READ"));
        writer = createUser(admin, with(base, "field:" + fieldIds.get("salary") + " READ",
                "field:" + fieldIds.get("salary") + " UPDATE"));
    }

    private static String[] with(String[] base, String... more) {
        return Stream.concat(Arrays.stream(base), Arrays.stream(more))
                .toArray(String[]::new);
    }

    private static String text(JsonNode node, String field) {
        return node.get(field).stringValue();
    }

    private String path() {
        return "/objects/" + text(object, "id");
    }

    @Test
    void 볼_수_없는_항목은_조회와_이력에_없다() {
        assertThat(get(path(), hidden.token()).expect(200).get("values").propertyNames())
                .containsExactlyInAnyOrder("name", "open");
        assertThat(get(path(), reader.token()).expect(200).get("values").propertyNames())
                .containsExactlyInAnyOrder("name", "open", "salary");
        assertThat(get("/classes/" + code + "/objects", hidden.token()).expect(200).get("items").get(0).get("values")
                .propertyNames()).containsExactlyInAnyOrder("name", "open");
        assertThat(get("/classes/" + code + "/objects/all", hidden.token()).expect(200).get(0).get("values")
                .propertyNames()).containsExactlyInAnyOrder("name", "open");
        assertThat(get(path() + "/history", hidden.token()).expect(200).get("items").get(0).get("values")
                .propertyNames()).containsExactlyInAnyOrder("name", "open");
        assertThat(get("/classes/" + code, hidden.token()).expect(200).get("fields").valueStream()
                .map(field -> text(field, "code"))).containsExactly("name", "open");
    }

    @Test
    void 볼_수_없는_항목으로_찾거나_정렬하지_못한다() {
        String list = "/classes/" + code + "/objects";
        for (String query : List.of("?filter=salary:gte:50", "?sort=salary,desc")) {
            get(list + query, hidden.token()).expect(400);
            get(list + "/all" + query, hidden.token()).expect(400);
            get(list + query, reader.token()).expect(200);
        }
        assertThat(get(list + "?keyword=숨은글", hidden.token()).expect(200).get("total").intValue()).isZero();
        assertThat(get(list + "?keyword=숨은글", admin).expect(200).get("total").intValue()).isEqualTo(1);
    }

    @Test
    void 연결과_첨부로도_새지_않는다() throws Exception {
        assertThat(get("/objects/" + target + "/references", hidden.token()).expect(200).get("total").intValue())
                .isZero();
        assertThat(get("/objects/" + target + "/references", admin).expect(200).get("total").intValue())
                .isEqualTo(1);
        assertThat(get("/objects/" + target + "/graph", hidden.token()).expect(200).get("nodes").size()).isEqualTo(1);
        assertThat(get("/objects/" + target + "/graph", admin).expect(200).get("nodes").size()).isEqualTo(2);
        assertThat(download(hidden.token(), file).getStatus()).isEqualTo(403);
        assertThat(download(admin, file).getStatus()).isEqualTo(200);
    }

    @Test
    void 엑셀과_위젯으로도_새지_않는다() throws Exception {
        byte[] excel = mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/classes/" + code + "/excel")
                .header("Authorization", "Bearer " + hidden.token())).andReturn().getResponse().getContentAsByteArray();
        try (ReadableWorkbook workbook = new ReadableWorkbook(new ByteArrayInputStream(excel))) {
            assertThat(workbook.getFirstSheet().read().get(0).stream().map(cell -> cell.getText()))
                    .containsExactly("ID", "버전", "name", "open");
        }
        String widget = id(createObject(admin, "Widget", Map.of("name", unique("합계"), "target", code, "view", "NUMBER",
                "sumField", "salary", "enabled", true)));
        assertThat(get("/dashboard", hidden.token()).expect(200).valueStream().map(item -> text(item, "id")))
                .doesNotContain(widget);
        assertThat(get("/dashboard", reader.token()).expect(200).valueStream().map(item -> text(item, "id")))
                .contains(widget);
    }

    @Test
    void 수정_권한이_있어야_고친다() {
        for (TestUser user : List.of(hidden, reader)) {
            assertThat(updateObject(user.token(), object, Map.of("salary", 200)).errorFields())
                    .containsExactly("salary");
            assertThat(createObject(user.token(), code, Map.of("name", "나", "salary", 1)).errorFields())
                    .containsExactly("salary");
        }
        // 볼 수 없는 항목은 고쳐도 그대로 남는다.
        JsonNode changed = updateObject(hidden.token(), object, Map.of("open", "바뀜")).expect(200);
        assertThat(changed.get("values").has("salary")).isFalse();
        assertThat(get(path(), admin).expect(200).get("values").get("salary").intValue()).isEqualTo(100);
        updateObject(writer.token(), changed, Map.of("salary", 200)).expect(200);
    }

    @Test
    void 클래스를_고칠_권한만으로는_제한을_풀지_못한다() {
        TestUser modeler = createUser(admin, "schema READ", "schema UPDATE");
        JsonNode current = get("/classes/" + code, modeler.token()).expect(200);
        assertThat(current.get("fields").size()).isEqualTo(6);
        Map<String, Object> body = new HashMap<>(Map.of("code", code, "name", code, "version",
                current.get("definition").get("version").intValue()));
        body.put("fields", current.get("fields").valueStream().map(field -> {
            Map<String, Object> request = new HashMap<>();
            for (String name : List.of("title", "required", "unique", "multiple", "searchable", "listed")) {
                request.put(name, field.get(name).booleanValue());
            }
            request.put("id", text(field, "id"));
            request.put("code", text(field, "code"));
            request.put("name", text(field, "name"));
            request.put("attributeId", text(field, "attributeId"));
            request.put("restricted", false);
            return request;
        }).toList());
        put("/classes/" + code, modeler.token(), body).expect(400);
        put("/classes/" + code, admin, body).expect(200);
        assertThat(get(path(), hidden.token()).expect(200).get("values").has("salary")).isTrue();
    }

    @Test
    void 제한할_수_없는_항목과_권한을_거부한다() {
        Map<String, Object> body = classBody(unique("C"), null,
                List.of(titleField(admin), field("a", attributeId(admin, "text"), "required", "restricted")));
        post("/classes", admin, body).expect(400);
        String role = id(createObject(admin, "Role", Map.of("name", unique("역할"))));
        put("/roles/" + role + "/grants", admin, Map.of("grants",
                List.of(Map.of("resource", "field:" + fieldIds.get("open"), "action", "READ")))).expect(400);
        put("/roles/" + role + "/grants", admin, Map.of("grants",
                List.of(Map.of("resource", "field:" + fieldIds.get("salary"), "action", "DELETE")))).expect(400);
        // 가지지 않은 항목 권한은 남에게 줄 수 없다.
        TestUser manager = createUser(admin, "security READ", "security UPDATE");
        put("/roles/" + role + "/grants", manager.token(), Map.of("grants",
                List.of(Map.of("resource", "field:" + fieldIds.get("salary"), "action", "READ")))).expect(403);
    }
}
