package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 기본 구성, 관계도, 대시보드의 테스트. */
class PackApiTests extends ApiTestSupport {

    private String admin;

    @BeforeEach
    void setUp() {
        admin = adminToken();
        get("/packs", admin).expect(200).valueStream().filter(pack -> !pack.get("installed").booleanValue())
                .forEach(pack -> post("/packs/" + text(pack, "code") + "/install", admin, null).expect(200));
    }

    private static String text(JsonNode node, String field) {
        return node.get(field).stringValue();
    }

    private static List<String> texts(JsonNode array, String field) {
        return array.valueStream().map(node -> text(node, field)).toList();
    }

    private String code(String group, String value) {
        return get("/codes/" + group, admin).expect(200).valueStream()
                .filter(code -> text(code, "value").equals(value)).findFirst().map(code -> text(code, "id"))
                .orElseThrow();
    }

    private JsonNode computer(Map<String, ?> values) {
        Map<String, Object> all = new HashMap<>(Map.of("name", unique("pc"), "assetNo", unique("A-"), "status",
                code("ASSET_STATUS", "IN_USE")));
        all.putAll(values);
        return createObject(admin, "Computer", all).expect(201);
    }

    private JsonNode widget(String token, String id) {
        return get("/dashboard", token).expect(200).valueStream().filter(widget -> text(widget, "id").equals(id))
                .findFirst().orElse(null);
    }

    private String createWidget(Map<String, ?> values) {
        Map<String, Object> all = new HashMap<>(Map.of("name", unique("widget"), "enabled", true));
        all.putAll(values);
        return id(createObject(admin, "Widget", all));
    }

    @Test
    void installsPacksOnceAndSharesVendor() {
        JsonNode packs = get("/packs", admin).expect(200);
        assertThat(texts(packs, "code")).contains("asset", "item");
        assertThat(packs.valueStream().allMatch(pack -> pack.get("installed").booleanValue())).isTrue();
        post("/packs/asset/install", admin, null).expect(409);
        post("/packs/nothing/install", admin, null).expect(404);
        assertThat(computer(Map.of("price", 1500000)).get("values").get("price").decimalValue())
                .isEqualByComparingTo("1500000");
    }

    @Test
    void installRequiresSchemaPermission() {
        TestUser reader = createUser(admin, "schema READ");
        get("/packs", reader.token()).expect(200);
        post("/packs/asset/install", reader.token(), null).expect(403);
        get("/packs", createUser(admin).token()).expect(403);
    }

    @Test
    void graphFollowsReferencesInBothDirections() {
        String vendor = id(createObject(admin, "Vendor", Map.of("name", unique("vendor"))));
        JsonNode first = computer(Map.of("vendor", vendor));
        JsonNode second = computer(Map.of("vendor", vendor));
        String firstId = text(first, "id");

        JsonNode near = get("/objects/" + firstId + "/graph", admin).expect(200);
        assertThat(text(near.get("nodes").get(0), "id")).isEqualTo(firstId);
        assertThat(texts(near.get("nodes"), "id")).contains(vendor).doesNotContain(text(second, "id"));
        assertThat(texts(near.get("nodes"), "classCode")).doesNotContain("Code");

        JsonNode far = get("/objects/" + firstId + "/graph?depth=2", admin).expect(200);
        assertThat(texts(far.get("nodes"), "id")).contains(vendor, text(second, "id"));
        assertThat(texts(far.get("edges"), "to")).contains(vendor);
        assertThat(far.get("truncated").booleanValue()).isFalse();
    }

    @Test
    void graphHidesClassesWithoutPermission() {
        String vendor = id(createObject(admin, "Vendor", Map.of("name", unique("vendor"))));
        String computer = text(computer(Map.of("vendor", vendor)), "id");
        TestUser reader = createUser(admin, "class:Computer READ");
        JsonNode graph = get("/objects/" + computer + "/graph", reader.token()).expect(200);
        assertThat(texts(graph.get("nodes"), "id")).containsExactly(computer);
        assertThat(graph.get("edges").size()).isZero();
        get("/objects/" + vendor + "/graph", reader.token()).expect(403);
    }

    @Test
    void dashboardCountsSumsAndGroups() {
        String field = unique("City");
        String className = createClass(admin, null, titleField(admin),
                field(field, attributeId(admin, "text"), "listed"),
                field("amount", attributeId(admin, "number"), "listed"));
        for (int i = 0; i < 12; i++) {
            createObject(admin, className, Map.of("name", "a" + i, field, "city" + i, "amount", i)).expect(201);
        }
        createObject(admin, className, Map.of("name", "last", field, "city11", "amount", 100)).expect(201);
        createObject(admin, className, Map.of("name", "none")).expect(201);

        JsonNode count = widget(admin, createWidget(Map.of("target", className, "view", "NUMBER")));
        assertThat(count.get("total").decimalValue()).isEqualByComparingTo("14");
        JsonNode sum = widget(admin,
                createWidget(Map.of("target", className, "view", "NUMBER", "sumField", "amount")));
        assertThat(sum.get("total").decimalValue()).isEqualByComparingTo("166");

        JsonNode bars = widget(admin, createWidget(
                Map.of("target", className, "view", "BAR", "groupField", field, "sumField", "amount"))).get("bars");
        assertThat(text(bars.get(0), "label")).isEqualTo("city11");
        assertThat(bars.get(0).get("value").decimalValue()).isEqualByComparingTo("111");
        assertThat(bars.valueStream().filter(bar -> bar.get("rest").booleanValue()).count()).isEqualTo(1);
        assertThat(bars.valueStream().map(bar -> bar.get("value").decimalValue())
                .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add)).isEqualByComparingTo("166");

        JsonNode recent = widget(admin, createWidget(Map.of("target", className, "view", "RECENT"))).get("recent");
        assertThat(recent.size()).isEqualTo(5);
        assertThat(text(recent.get(0), "name")).isEqualTo("none");
    }

    @Test
    void dashboardGroupsBySubclassAndReference() {
        computer(Map.of());
        JsonNode byClass = widget(admin, createWidget(Map.of("target", "Asset", "view", "BAR")));
        assertThat(texts(byClass.get("bars"), "key")).contains("Computer");
        JsonNode byStatus = widget(admin,
                createWidget(Map.of("target", "Asset", "view", "BAR", "groupField", "status")));
        assertThat(texts(byStatus.get("bars"), "label")).contains("사용 중");
    }

    @Test
    void dashboardHidesClassesWithoutPermission() {
        String className = createClass(admin, null, titleField(admin));
        String id = createWidget(Map.of("target", className, "view", "NUMBER"));
        assertThat(widget(createUser(admin).token(), id)).isNull();
        assertThat(widget(createUser(admin, "class:" + className + " READ").token(), id)).isNotNull();
        get("/dashboard", null).expect(401);
    }

    @Test
    void widgetRejectsWrongFields() {
        String className = createClass(admin, null, titleField(admin),
                field("memo", attributeId(admin, "longText")));
        Map<String, Object> base = new HashMap<>(
                Map.of("name", "w", "enabled", true, "target", className, "view", "BAR"));
        base.put("groupField", "memo");
        assertThat(createObject(admin, "Widget", base).errorFields()).containsExactly("groupField");
        base.put("groupField", "name");
        base.put("sumField", "name");
        assertThat(createObject(admin, "Widget", base).errorFields()).containsExactly("sumField");
        base.put("target", unique("None"));
        assertThat(createObject(admin, "Widget", base).errorFields()).contains("target");
    }
}
