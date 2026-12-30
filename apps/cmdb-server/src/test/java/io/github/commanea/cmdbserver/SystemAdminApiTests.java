package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 계층, 세션, 계정 상태, 감사 기록의 테스트. */
class SystemAdminApiTests extends ApiTestSupport {

    private String admin;

    @BeforeEach
    void setUp() {
        admin = adminToken();
    }

    private JsonNode department(String name, String parentId, int order) {
        Map<String, Object> values = new java.util.HashMap<>(
                Map.of("name", name, "departmentCode", unique("D"), "sortOrder", order));
        values.put("parent", parentId);
        return createObject(admin, "Department", values).expect(201);
    }

    private static String text(JsonNode node, String field) {
        return node.get(field).stringValue();
    }

    private static Map<String, Object> item(JsonNode object, Map<String, ?> values) {
        return Map.of("id", text(object, "id"), "version", object.get("version").intValue(), "values", values);
    }

    @Test
    void 여러_객체의_순서를_한꺼번에_바꾸고_전체를_순서대로_조회한다() {
        JsonNode root = department("본부", null, 10);
        JsonNode first = department("가", text(root, "id"), 10);
        JsonNode second = department("나", text(root, "id"), 20);
        put("/objects", admin, Map.of("items",
                List.of(item(second, Map.of("sortOrder", 10)), item(first, Map.of("sortOrder", 20))))).expect(200);
        String filter = "?sort=sortOrder&filter=parent:eq:" + text(root, "id");
        assertThat(get("/classes/Department/objects/all" + filter, admin).expect(200).valueStream()
                .map(node -> text(node, "name"))).containsExactly("나", "가");
    }

    @Test
    void 한꺼번에_수정하다_하나라도_실패하면_모두_되돌린다() {
        JsonNode first = department("가", null, 10);
        JsonNode second = department("나", null, 20);
        updateObject(admin, second, Map.of("sortOrder", 30)).expect(200);
        put("/objects", admin, Map.of("items",
                List.of(item(first, Map.of("sortOrder", 99)), item(second, Map.of("sortOrder", 98))))).expect(409);
        assertThat(get("/objects/" + text(first, "id"), admin).expect(200).get("values").get("sortOrder").intValue())
                .isEqualTo(10);
        // 서로를 상위로 만드는 순환도 거부한다.
        put("/objects", admin, Map.of("items", List.of(
                item(first, Map.of("parent", text(second, "id"))),
                Map.of("id", text(second, "id"), "version", 1, "values", Map.of("parent", text(first, "id"))))))
                .expect(400);
        put("/objects", admin, Map.of("items", List.of())).expect(400);
    }

    @Test
    void 한꺼번에_수정하거나_전체를_볼_때도_권한을_확인한다() {
        JsonNode target = department("가", null, 10);
        TestUser reader = createUser(admin, "class:Department READ");
        get("/classes/Department/objects/all", reader.token()).expect(200);
        get("/classes/Menu/objects/all", reader.token()).expect(403);
        put("/objects", reader.token(), Map.of("items", List.of(item(target, Map.of("sortOrder", 1))))).expect(403);
    }

    @Test
    void 자기_세션을_보고_끊는다() {
        TestUser user = createUser(admin);
        String other = token(login(user.loginId(), PASSWORD));
        JsonNode sessions = get("/me/sessions", user.token()).expect(200);
        assertThat(sessions.get("items").size()).isEqualTo(2);
        assertThat(sessions.toString()).doesNotContainIgnoringCase("hash");
        String current = text(sessions, "currentId");
        delete("/me/sessions", user.token()).expect(204);
        get("/me", other).expect(401);
        get("/me", user.token()).expect(200);
        // 다른 사용자의 세션은 있는지도 알려 주지 않는다.
        String adminSession = text(get("/me/sessions", admin).expect(200), "currentId");
        delete("/me/sessions/" + adminSession, user.token()).expect(404);
        delete("/me/sessions/" + current, user.token()).expect(204);
        get("/me", user.token()).expect(401);
    }

    @Test
    void 보안_권한이_있으면_다른_사용자의_세션을_끊는다() {
        TestUser manager = createUser(admin, "security READ", "security UPDATE");
        TestUser user = createUser(admin);
        JsonNode found = get("/sessions?keyword=" + user.loginId(), manager.token()).expect(200);
        assertThat(found.get("total").intValue()).isOne();
        delete("/sessions/" + text(found.get("items").get(0), "id"), manager.token()).expect(204);
        get("/me", user.token()).expect(401);
        assertThat(get("/sessions?userId=" + user.id(), manager.token()).expect(200).get("total").intValue()).isZero();

        String adminSession = text(get("/me/sessions", admin).expect(200), "currentId");
        delete("/sessions/" + adminSession, manager.token()).expect(403);
        TestUser plain = createUser(admin);
        get("/sessions", plain.token()).expect(403);
        delete("/sessions/" + adminSession, plain.token()).expect(403);
    }

    @Test
    void 잠긴_계정을_보고_푼다() {
        TestUser user = createUser(admin);
        for (int i = 0; i < 5; i++) {
            login(user.loginId(), "Wrong-Password-1").expect(401);
        }
        String path = "/users/" + user.id();
        JsonNode locked = get(path + "/account", admin).expect(200);
        assertThat(locked.get("lockedUntil").isNull()).isFalse();
        assertThat(locked.get("lastLoginAt").isNull()).isFalse();
        login(user.loginId(), PASSWORD).expect(401);
        post(path + "/unlock", user.token(), null).expect(403);
        get(path + "/account", user.token()).expect(403);
        post(path + "/unlock", admin, null).expect(204);
        login(user.loginId(), PASSWORD).expect(200);
        assertThat(get(path + "/account", admin).expect(200).get("lockedUntil").isNull()).isTrue();
        TestUser manager = createUser(admin, "security UPDATE");
        post("/users/" + text(get("/me", admin).expect(200), "id") + "/unlock", manager.token(), null).expect(403);
        post("/users/none/unlock", admin, null).expect(404);
    }

    @Test
    void 감사_기록을_조건으로_찾는다() {
        TestUser user = createUser(admin);
        login(user.loginId(), "Wrong-Password-1").expect(401);
        String target = "/audit-logs?keyword=" + user.id();
        JsonNode failed = get(target + "&event=LOGIN&success=false", admin).expect(200);
        assertThat(failed.get("total").intValue()).isOne();
        assertThat(text(failed.get("items").get(0), "targetName")).isEqualTo(user.loginId());
        assertThat(get("/audit-logs?event=LOGIN&success=true&keyword=" + user.loginId(), admin).expect(200)
                .get("total").intValue()).isPositive();
        assertThat(get(target + "&to=2020-01-01T00:00:00Z", admin).expect(200).get("total").intValue()).isZero();
        assertThat(get(target + "&from=2020-01-01T00:00:00Z", admin).expect(200).get("total").intValue())
                .isPositive();
        get("/audit-logs?event=NONE", admin).expect(400);
        get("/audit-logs?from=today", admin).expect(400);
    }

    @Test
    void 감사_기록은_조회_권한만_줄_수_있다() {
        get("/audit-logs", createUser(admin, "security READ").token()).expect(403);
        TestUser auditor = createUser(admin, "audit READ");
        get("/audit-logs", auditor.token()).expect(200);
        put("/roles/" + auditor.roleId() + "/grants", admin,
                Map.of("grants", List.of(Map.of("resource", "audit", "action", "DELETE")))).expect(400);
        assertThat(get("/me/menus", auditor.token()).expect(200).valueStream()
                .filter(menu -> !menu.get("path").isNull()).map(menu -> text(menu, "path")))
                .containsExactly("/boards", "/audit-logs");
    }

    @Test
    void 코드_메뉴는_하나로_합쳐진다() {
        List<String> paths = get("/me/menus", admin).expect(200).valueStream()
                .filter(menu -> !menu.get("path").isNull()).map(menu -> text(menu, "path")).toList();
        assertThat(paths).contains("/codes", "/sessions").doesNotContain("/objects/Code", "/objects/CodeGroup");
    }
}
