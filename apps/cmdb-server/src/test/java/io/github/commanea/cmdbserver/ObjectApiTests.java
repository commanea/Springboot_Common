package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 객체의 테스트. */
class ObjectApiTests extends ApiTestSupport {

    private String admin;

    @BeforeEach
    void setUp() {
        admin = adminToken();
    }

    @Test
    void 모든_자료형을_저장하고_그대로_돌려준다() {
        String code = createClass(admin, null, titleField(admin),
                field("memo", attributeId(admin, "longText")), field("price", attributeId(admin, "number")),
                field("used", attributeId(admin, "yesNo")), field("bought", attributeId(admin, "date")),
                field("checked", attributeId(admin, "dateTime")), field("owner", attributeId(admin, "refUser")),
                field("position", attributeId(admin, "codePosition")),
                field("tags", attributeId(admin, "text"), "multiple"));
        String userId = get("/me", admin).expect(200).get("id").stringValue();
        String position = get("/codes/POSITION", admin).expect(200).get(0).get("id").stringValue();
        String memo = "가나다 😀\n".repeat(1000);
        Map<String, Object> values = new HashMap<>(Map.of("name", " 노트북 😀 ", "memo", memo, "price", 1234567.89,
                "used", false, "bought", "2027-01-31", "checked", "2027-01-31T09:00:00+09:00", "owner", userId,
                "position", position, "tags", List.of("b", "a", "")));
        JsonNode created = createObject(admin, code, values).expect(201);

        JsonNode saved = get("/objects/" + created.get("id").stringValue(), admin).expect(200);
        assertThat(saved).isEqualTo(created);
        JsonNode actual = saved.get("values");
        assertThat(saved.get("name").stringValue()).isEqualTo("노트북 😀");
        assertThat(saved.get("createdByName").stringValue()).isEqualTo("관리자");
        assertThat(actual.get("memo").stringValue()).isEqualTo(memo);
        assertThat(actual.get("price").doubleValue()).isEqualTo(1234567.89);
        assertThat(actual.get("used").booleanValue()).isFalse();
        assertThat(actual.get("bought").stringValue()).isEqualTo("2027-01-31");
        assertThat(actual.get("checked").stringValue()).isEqualTo("2027-01-31T00:00:00Z");
        assertThat(actual.get("owner").get("name").stringValue()).isEqualTo("관리자");
        assertThat(actual.get("position").get("name").stringValue()).isEqualTo("사원");
        assertThat(actual.get("tags").valueStream().map(JsonNode::stringValue)).containsExactly("b", "a");
    }

    @Test
    void 여러_사용자가_동시에_등록하고_고칠_수_있다() {
        String code = createClass(admin, null, titleField(admin),
                field("tag", attributeId(admin, "text"), "unique"), field("price", attributeId(admin, "number")));
        List<Integer> statuses;
        try (Threads threads = new Threads(8)) {
            statuses = threads.run(200, i -> {
                Response created = createObject(admin, code, Map.of("name", "동시 " + i, "tag", unique("tag")));
                return created.status() != 201 ? created.status()
                        : updateObject(admin, created.body(), Map.of("price", i, "tag", unique("tag"))).status();
            });
        }
        assertThat(statuses).hasSize(200).containsOnly(200);
        assertThat(get("/classes/" + code + "/objects?size=1", admin).expect(200).get("total").intValue())
                .isEqualTo(200);
    }

    /** 같은 일을 여러 스레드에서 실행한다. */
    private record Threads(ExecutorService executor) implements AutoCloseable {

        Threads(int count) {
            this(Executors.newFixedThreadPool(count));
        }

        List<Integer> run(int times, IntFunction<Integer> task) {
            return IntStream.range(0, times)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> task.apply(i), executor)).toList().stream()
                    .map(CompletableFuture::join).toList();
        }

        @Override
        public void close() {
            executor.shutdownNow();
        }
    }

    @Test
    void 틀린_항목을_한꺼번에_알려_준다() {
        String limited = createAttribute(admin, "NUMBER", Map.of("minValue", 0, "maxValue", 10));
        String pattern = createAttribute(admin, "TEXT", Map.of("pattern", "[A-Z]{3}", "maxLength", 3));
        String slow = createAttribute(admin, "TEXT", Map.of("pattern", "(a+)+b"));
        String code = createClass(admin, null, titleField(admin), field("count", limited), field("code", pattern),
                field("slow", slow), field("day", attributeId(admin, "date")),
                field("owner", attributeId(admin, "refUser")), field("big", attributeId(admin, "number")));
        Map<String, Object> values = Map.of("count", 11, "code", "abc", "slow", "a".repeat(60), "day", "2027-02-30",
                "owner", "none", "big", "1e999999999", "unknown", 1);
        assertThat(createObject(admin, code, values).errorFields()).containsExactlyInAnyOrder(
                "unknown", "name", "count", "code", "slow", "day", "owner", "big");
        assertThat(createObject(admin, code, Map.of("name", List.of("a", "b"))).errorFields())
                .containsExactly("name");
    }

    @Test
    void 보낸_항목만_고치고_동시_수정을_막는다() {
        String code = createClass(admin, null, titleField(admin), field("memo", attributeId(admin, "text")),
                field("price", attributeId(admin, "number")));
        JsonNode created = createObject(admin, code, Map.of("name", "a", "memo", "m", "price", 100)).expect(201);
        Map<String, Object> change = new HashMap<>();
        change.put("memo", null);
        JsonNode updated = updateObject(admin, created, change).expect(200);
        assertThat(updated.get("values").has("memo")).isFalse();
        assertThat(updated.get("values").get("price").intValue()).isEqualTo(100);
        assertThat(updateObject(admin, created, Map.of("name", "b")).expect(409).get("code").stringValue())
                .isEqualTo("VERSION_CONFLICT");
        assertThat(updateObject(admin, updated, Map.of("name", " ")).errorFields()).containsExactly("name");
        assertThat(get("/objects/" + created.get("id").stringValue(), admin).expect(200)).isEqualTo(updated);

        JsonNode renamed = updateObject(admin, updated, Map.of("name", "b")).expect(200);
        assertThat(renamed.get("name").stringValue()).isEqualTo("b");
        JsonNode history = get("/objects/" + created.get("id").stringValue() + "/history", admin).expect(200);
        assertThat(history.get("items").findValuesAsString("action")).containsExactly("UPDATE", "UPDATE", "CREATE");
        assertThat(history.get("items").get(2).get("values").get("memo").stringValue()).isEqualTo("m");
    }

    @Test
    void 중복_금지는_자신을_빼고_검사하고_지우면_풀린다() {
        String code = createClass(admin, null, titleField(admin),
                field("serial", attributeId(admin, "number"), "unique"));
        JsonNode first = createObject(admin, code, Map.of("name", "a", "serial", 1.5)).expect(201);
        assertThat(createObject(admin, code, Map.of("name", "b", "serial", "1.50")).errorFields())
                .containsExactly("serial");
        JsonNode updated = updateObject(admin, first, Map.of("name", "c", "serial", 1.5)).expect(200);
        delete("/objects/" + first.get("id").stringValue() + "?version=" + updated.get("version").intValue(), admin)
                .expect(204);
        createObject(admin, code, Map.of("name", "b", "serial", 1.5)).expect(201);
    }

    @Test
    void 참조_중이면_지우지_못하고_연결된_객체를_보여_준다() {
        String target = createClass(admin, null, titleField(admin));
        String reference = createAttribute(admin, "CLASS", Map.of("refClassCode", target));
        String source = createClass(admin, null, titleField(admin), field("links", reference, "multiple"));
        JsonNode server = createObject(admin, target, Map.of("name", "서버")).expect(201);
        String serverId = server.get("id").stringValue();
        assertThat(createObject(admin, source, Map.of("name", "x", "links", List.of(serverId, serverId)))
                .errorFields()).containsExactly("links");
        JsonNode app = createObject(admin, source, Map.of("name", "앱", "links", List.of(serverId))).expect(201);

        delete("/objects/" + serverId + "?version=0", admin).expect(409);
        JsonNode references = get("/objects/" + serverId + "/references", admin).expect(200);
        assertThat(references.get("total").intValue()).isOne();
        assertThat(references.get("items").get(0).get("name").stringValue()).isEqualTo("앱");

        updateObject(admin, app, Map.of("links", List.of())).expect(200);
        delete("/objects/" + serverId + "?version=5", admin).expect(409);
        delete("/objects/" + serverId + "?version=0", admin).expect(204);
        get("/objects/" + serverId, admin).expect(404);
        delete("/classes/" + target + "?version=0", admin).expect(409);
    }

    @Test
    void 검색과_정렬과_페이지가_동작한다() {
        String text = attributeId(admin, "text");
        String parent = createClass(admin, null, titleField(admin), field("maker", text, "searchable"),
                field("price", attributeId(admin, "number")), field("day", attributeId(admin, "date")),
                field("used", attributeId(admin, "yesNo")), field("memo", attributeId(admin, "longText")));
        String child = createClass(admin, parent, field("cpu", text));
        createObject(admin, parent, Map.of("name", "A 100%", "maker", "Samsung", "price", 9, "day", "2027-01-01",
                "used", true, "memo", "첫 번째 메모")).expect(201);
        createObject(admin, parent, Map.of("name", "B", "maker", "LG", "price", 100, "day", "2027-02-01",
                "used", false)).expect(201);
        createObject(admin, child, Map.of("name", "C", "maker", "lg:x", "cpu", "i7")).expect(201);

        assertThat(names(parent, "sort=name")).containsExactly("A 100%", "B", "C");
        assertThat(names(parent, "sort=price")).containsExactly("A 100%", "B", "C");
        assertThat(names(parent, "sort=price,desc")).containsExactly("B", "A 100%", "C");
        assertThat(names(parent, "")).containsExactly("C", "B", "A 100%");
        assertThat(names(parent, "keyword=LG&sort=name")).containsExactly("B", "C");
        assertThat(names(parent, "keyword=%25")).containsExactly("A 100%");
        assertThat(names(parent, "filter=price:gte:10")).containsExactly("B");
        assertThat(names(parent, "filter=day:lte:2027-01-31&filter=used:eq:true")).containsExactly("A 100%");
        assertThat(names(parent, "filter=maker:eq:lg:x")).containsExactly("C");
        assertThat(names(parent, "filter=memo:contains:" + encode("번째"))).containsExactly("A 100%");
        assertThat(names(child, "sort=cpu")).containsExactly("C");

        JsonNode page = get("/classes/" + parent + "/objects?sort=name&size=2&page=1", admin).expect(200);
        assertThat(page.get("total").intValue()).isEqualTo(3);
        assertThat(page.get("items").findValuesAsString("cpu")).containsExactly("i7");

        for (String wrong : List.of("sort=none", "filter=price", "filter=none:eq:1", "filter=price:eq:x",
                "filter=price:contains:1", "size=101", "page=-1")) {
            get("/classes/" + parent + "/objects?" + wrong, admin).expect(400);
        }
    }

    @Test
    void 추상_클래스에는_객체를_만들지_못한다() {
        Map<String, Object> body = classBody(unique("Class"), null, List.of(titleField(admin)));
        body.put("abstractClass", true);
        String code = post("/classes", admin, body).expect(201).get("definition").get("code").stringValue();
        createObject(admin, code, Map.of("name", "a")).expect(409);
    }

    @Test
    void 부서의_상위는_순환하지_못한다() {
        JsonNode top = department("본부", null);
        JsonNode middle = department("팀", top);
        JsonNode bottom = department("파트", middle);
        assertThat(updateObject(admin, top, Map.of("parent", bottom.get("id").stringValue())).errorFields())
                .containsExactly("parent");
        assertThat(updateObject(admin, top, Map.of("parent", top.get("id").stringValue())).errorFields())
                .containsExactly("parent");
        updateObject(admin, bottom, Map.of("parent", top.get("id").stringValue())).expect(200);
    }

    @Test
    void 다른_그룹이나_사용하지_않는_코드는_고를_수_없다() {
        String group = unique("G");
        JsonNode groupObject = createObject(admin, "CodeGroup", Map.of("name", "상태", "groupCode", group)).expect(201);
        String groupId = groupObject.get("id").stringValue();
        String on = id(createObject(admin, "Code",
                Map.of("name", "정상", "codeGroup", groupId, "codeValue", "ON", "enabled", true)));
        String off = id(createObject(admin, "Code",
                Map.of("name", "폐기", "codeGroup", groupId, "codeValue", "OFF", "enabled", false)));
        String other = get("/codes/POSITION", admin).expect(200).get(0).get("id").stringValue();
        String attribute = createAttribute(admin, "CODE", Map.of("codeGroup", group));
        String code = createClass(admin, null, titleField(admin), field("state", attribute));

        createObject(admin, code, Map.of("name", "a", "state", on)).expect(201);
        for (String wrong : Arrays.asList(off, other)) {
            assertThat(createObject(admin, code, Map.of("name", "a", "state", wrong)).errorFields())
                    .containsExactly("state");
        }
        updateObject(admin, groupObject, Map.of("groupCode", unique("G"))).expect(409);
        updateObject(admin, groupObject, Map.of("name", "상태 코드")).expect(200);
    }

    private JsonNode department(String name, JsonNode parent) {
        Map<String, Object> values = new HashMap<>(Map.of("name", name, "departmentCode", unique("D")));
        if (parent != null) {
            values.put("parent", parent.get("id").stringValue());
        }
        return createObject(admin, "Department", values).expect(201);
    }

    private List<String> names(String classCode, String query) {
        return get("/classes/" + classCode + "/objects?" + query, admin).expect(200).get("items").valueStream()
                .map(item -> item.get("name").stringValue()).toList();
    }
}
