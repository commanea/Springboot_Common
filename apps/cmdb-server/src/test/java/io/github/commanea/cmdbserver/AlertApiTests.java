package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.commanea.cmdbserver.dashboard.AlertMailer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;

/** 다가오는 날짜와 모자란 수량을 첫 화면과 메일로 알리는지 확인하는 테스트. */
@TestPropertySource(properties = {"spring.mail.host=mail.test", "cmdb.mail.from=cmdb@example.com",
        "cmdb.mail.public-url=https://cmdb.example.com"})
class AlertApiTests extends ApiTestSupport {

    private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Seoul"));

    @Autowired
    private AlertMailer alertMailer;
    @Autowired
    private CapturedMails mails;

    private String admin;
    private String code;

    @BeforeEach
    void setUp() {
        admin = adminToken();
        code = createClass(admin, null, titleField(admin), field("until", attributeId(admin, "date")),
                field("stock", attributeId(admin, "number")), field("safety", attributeId(admin, "number")),
                field("enabled", attributeId(admin, "yesNo")));
    }

    private String widget(Map<String, ?> values) {
        Map<String, Object> all = new HashMap<>(Map.of("name", unique("알림"), "target", code, "enabled", true));
        all.putAll(values);
        return id(createObject(admin, "Widget", all));
    }

    private JsonNode shown(String token, String id) {
        return get("/dashboard", token).expect(200).valueStream()
                .filter(item -> item.get("id").stringValue().equals(id)).findFirst().orElse(null);
    }

    private static List<String> names(JsonNode widget) {
        return widget.get("watch").get("items").valueStream().map(item -> item.get("name").stringValue()).toList();
    }

    @Test
    void 기간_안에_다가오는_날짜만_가까운_것부터_보인다() {
        Map.of("지남", -1, "오늘", 0, "경계", 30, "멀다", 31).forEach((name, days) ->
                createObject(admin, code, Map.of("name", name, "until", TODAY.plusDays(days).toString())).expect(201));
        createObject(admin, code, Map.of("name", "꺼짐", "until", TODAY.toString(), "enabled", false)).expect(201);
        JsonNode widget = shown(admin, widget(Map.of("view", "DUE", "watchField", "until", "days", 30)));
        assertThat(names(widget)).containsExactly("오늘", "경계");
        assertThat(widget.get("total").intValue()).isEqualTo(2);
        assertThat(widget.get("watch").get("until").stringValue()).isEqualTo(TODAY.plusDays(30).toString());
    }

    @Test
    void 기준_이하인_것만_많이_모자란_것부터_보인다() {
        createObject(admin, code, Map.of("name", "같음", "stock", 5, "safety", 5)).expect(201);
        createObject(admin, code, Map.of("name", "넉넉", "stock", 6, "safety", 5)).expect(201);
        createObject(admin, code, Map.of("name", "부족", "stock", 1, "safety", 5)).expect(201);
        createObject(admin, code, Map.of("name", "기준없음", "stock", 0)).expect(201);
        JsonNode widget = shown(admin, widget(Map.of("view", "SHORTAGE", "watchField", "stock", "limitField",
                "safety")));
        assertThat(names(widget)).containsExactly("부족", "같음");
        assertThat(widget.get("watch").get("items").get(0).get("limit").stringValue()).isEqualTo("5");
    }

    @Test
    void 필요한_설정이_없으면_저장하지_못한다() {
        Map<String, Object> base = Map.of("name", "a", "target", code, "enabled", true);
        for (Map<String, Object> wrong : List.<Map<String, Object>>of(Map.of("view", "DUE", "days", 3),
                Map.of("view", "DUE", "watchField", "until"), Map.of("view", "DUE", "watchField", "stock", "days", 3),
                Map.of("view", "SHORTAGE", "watchField", "stock"))) {
            Map<String, Object> values = new HashMap<>(base);
            values.putAll(wrong);
            createObject(admin, "Widget", values).expect(400);
        }
    }

    @Test
    void 새로_해당하는_것만_볼_수_있는_사람에게_메일로_알린다() {
        TestUser allowed = createUser(admin, "class:" + code + " READ");
        TestUser denied = createUser(admin);
        List<String> roles = List.of(allowed.roleId(), denied.roleId());
        for (TestUser user : List.of(allowed, denied)) {
            JsonNode current = get("/objects/" + user.id(), admin).expect(200);
            updateObject(admin, current, Map.of("email", email(user))).expect(200);
        }
        String name = unique("재고");
        widget(Map.of("name", name, "view", "SHORTAGE", "watchField", "stock", "limitField", "safety",
                "mailRoles", roles));
        JsonNode item = createObject(admin, code, Map.of("name", "볼펜", "stock", 1, "safety", 5)).expect(201);
        alertMailer.send();
        alertMailer.send();
        assertThat(mails.find(email(allowed), name)).singleElement().asString()
                .contains("볼펜 (stock 1, safety 5)", "https://cmdb.example.com/objects/" + code + "/" + idOf(item));
        assertThat(mails.find(email(denied), name)).isEmpty();

        // 채웠다가 다시 모자라면 또 알린다.
        JsonNode filled = updateObject(admin, item, Map.of("stock", 9)).expect(200);
        alertMailer.send();
        updateObject(admin, filled, Map.of("stock", 2)).expect(200);
        alertMailer.send();
        assertThat(mails.find(email(allowed), name)).hasSize(2);
    }


    private static String idOf(JsonNode node) {
        return node.get("id").stringValue();
    }

    private static String email(TestUser user) {
        return user.loginId().toLowerCase() + "@example.com";
    }
}
