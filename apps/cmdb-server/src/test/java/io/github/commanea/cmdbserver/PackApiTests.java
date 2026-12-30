package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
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
    void 한_번만_설치하고_거래처를_함께_쓴다() {
        JsonNode packs = get("/packs", admin).expect(200);
        assertThat(texts(packs, "code")).contains("asset", "item");
        assertThat(packs.valueStream().allMatch(pack -> pack.get("installed").booleanValue())).isTrue();
        post("/packs/asset/install", admin, null).expect(409);
        post("/packs/nothing/install", admin, null).expect(404);
        assertThat(computer(Map.of("price", 1500000)).get("values").get("price").decimalValue())
                .isEqualByComparingTo("1500000");
    }

    @Test
    void 설치에는_데이터_모델_권한이_필요하다() {
        TestUser reader = createUser(admin, "schema READ");
        get("/packs", reader.token()).expect(200);
        post("/packs/asset/install", reader.token(), null).expect(403);
        get("/packs", createUser(admin).token()).expect(403);
    }

    private String item(int stock) {
        return id(createObject(admin, "Item", Map.of("name", unique("item"), "itemCode", unique("I-"),
                "unit", code("ITEM_UNIT", "EA"), "stock", stock, "enabled", true)));
    }

    private Response move(String token, String item, String kind, Object quantity) {
        return createObject(token, "StockMovement", Map.of("name", unique("move"), "item", item,
                "kind", code("STOCK_MOVE", kind), "quantity", quantity, "movedOn", "2027-01-31"));
    }

    private void assertStock(String item, String expected) {
        assertThat(get("/objects/" + item, admin).expect(200).get("values").get("stock").decimalValue())
                .isEqualByComparingTo(expected);
    }

    @Test
    void 입출고를_등록하면_재고가_바뀐다() {
        String item = item(10);
        move(admin, item, "IN", 5.5).expect(201);
        assertStock(item, "15.5");
        move(admin, item, "OUT", 4).expect(201);
        assertStock(item, "11.5");
        move(admin, item, "RETURN", 1).expect(201);
        assertStock(item, "12.5");
        assertThat(move(admin, item, "OUT", 13).errorFields()).containsExactly("quantity");
        assertStock(item, "12.5");
        move(admin, item, "ADJUST", 7).expect(201);
        assertStock(item, "7");
        TestUser keeper = createUser(admin, "class:StockMovement CREATE", "class:StockMovement READ",
                "class:Item READ", "class:Code READ");
        move(keeper.token(), item, "OUT", 7).expect(201);
        assertStock(item, "0");
        get("/objects/" + item + "/history", admin).expect(200);
    }

    @Test
    void 재고에_반영한_이력은_제목만_고칠_수_있다() {
        String item = item(10);
        JsonNode moved = move(admin, item, "IN", 5).expect(201);
        updateObject(admin, moved, Map.of("quantity", 6)).expect(409);
        updateObject(admin, moved, Map.of("item", item(1))).expect(409);
        updateObject(admin, moved, Map.of("kind", code("STOCK_MOVE", "OUT"))).expect(409);
        delete("/objects/" + text(moved, "id") + "?version=0", admin).expect(409);
        updateObject(admin, moved, Map.of("name", "고친 제목", "quantity", 5)).expect(200);
        assertStock(item, "15");
    }

    @Test
    void 동시에_출고해도_재고가_어긋나지_않는다() {
        String item = item(30);
        ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            List<Integer> statuses = IntStream.range(0, 40)
                    .mapToObj(i -> CompletableFuture.supplyAsync(() -> move(admin, item, "OUT", 1).status(), executor))
                    .toList().stream().map(CompletableFuture::join).toList();
            assertThat(statuses.stream().filter(status -> status == 201)).hasSize(30);
            assertThat(statuses.stream().filter(status -> status == 400)).hasSize(10);
        } finally {
            executor.shutdownNow();
        }
        assertStock(item, "0");
    }

    @Test
    void 관계도는_양쪽_방향의_참조를_따라간다() {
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
    void 관계도는_볼_수_없는_클래스를_숨긴다() {
        String vendor = id(createObject(admin, "Vendor", Map.of("name", unique("vendor"))));
        String computer = text(computer(Map.of("vendor", vendor)), "id");
        TestUser reader = createUser(admin, "class:Computer READ");
        JsonNode graph = get("/objects/" + computer + "/graph", reader.token()).expect(200);
        assertThat(texts(graph.get("nodes"), "id")).containsExactly(computer);
        assertThat(graph.get("edges").size()).isZero();
        get("/objects/" + vendor + "/graph", reader.token()).expect(403);
    }

    @Test
    void 위젯은_수와_합계를_나누어_계산한다() {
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
    void 위젯은_하위_클래스와_참조로_나눈다() {
        computer(Map.of());
        JsonNode byClass = widget(admin, createWidget(Map.of("target", "Asset", "view", "BAR")));
        assertThat(texts(byClass.get("bars"), "key")).contains("Computer");
        JsonNode byStatus = widget(admin,
                createWidget(Map.of("target", "Asset", "view", "BAR", "groupField", "status")));
        assertThat(texts(byStatus.get("bars"), "label")).contains("사용 중");
    }

    @Test
    void 볼_수_없는_클래스의_위젯은_숨긴다() {
        String className = createClass(admin, null, titleField(admin));
        String id = createWidget(Map.of("target", className, "view", "NUMBER"));
        assertThat(widget(createUser(admin).token(), id)).isNull();
        assertThat(widget(createUser(admin, "class:" + className + " READ").token(), id)).isNotNull();
        get("/dashboard", null).expect(401);
    }

    @Test
    void 위젯에_쓸_수_없는_항목을_거부한다() {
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
