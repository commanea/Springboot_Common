package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;

/** 역할별 권한의 테스트. */
class PermissionApiTests extends ApiTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String admin;

    @BeforeEach
    void setUp() {
        admin = adminToken();
    }

    @Test
    void 권한이_없으면_모두_거부하고_기록한다() {
        TestUser user = createUser(admin);
        String code = createClass(admin, null, titleField(admin));
        String objectId = id(createObject(admin, code, Map.of("name", "a")));
        get("/classes", user.token()).expect(200).forEach(item -> assertThat(item).isNull());
        get("/classes/" + code, user.token()).expect(403);
        get("/classes/" + code + "/objects", user.token()).expect(403);
        createObject(user.token(), code, Map.of("name", "b")).expect(403);
        get("/objects/" + objectId, user.token()).expect(403);
        get("/objects/" + objectId + "/history", user.token()).expect(403);
        get("/objects/" + objectId + "/references", user.token()).expect(403);
        put("/objects/" + objectId, user.token(), Map.of("values", Map.of(), "version", 0)).expect(403);
        delete("/objects/" + objectId + "?version=0", user.token()).expect(403);
        get("/attributes", user.token()).expect(403);
        post("/classes", user.token(), classBody(unique("Class"), null, List.of())).expect(403);
        get("/roles/" + user.roleId() + "/grants", user.token()).expect(403);
        post("/users/" + user.id() + "/password-reset", user.token(), null).expect(403);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_audit_log WHERE event_type = 'ACCESS_DENIED' AND actor_id = ?",
                Integer.class, user.id())).isGreaterThanOrEqualTo(12);
    }

    @Test
    void 준_동작만_할_수_있고_회수하면_바로_막힌다() {
        String code = createClass(admin, null, titleField(admin));
        TestUser user = createUser(admin, "class:" + code + " READ", "class:" + code + " CREATE");
        JsonNode created = createObject(user.token(), code, Map.of("name", "a")).expect(201);
        updateObject(user.token(), created, Map.of("name", "b")).expect(403);
        put("/roles/" + user.roleId() + "/grants", admin, Map.of("grants", List.of())).expect(200);
        get("/objects/" + created.get("id").stringValue(), user.token()).expect(403);
    }

    @Test
    void 전체_클래스_권한은_시스템_클래스를_바꾸거나_사용자를_보지_못한다() {
        TestUser user = createUser(admin, "class:* READ", "class:* CREATE", "class:* UPDATE", "class:* DELETE");
        String code = createClass(admin, null, titleField(admin));
        createObject(user.token(), code, Map.of("name", "a")).expect(201);
        get("/classes/Department/objects", user.token()).expect(200);
        createObject(user.token(), "Department", Map.of("name", "a", "departmentCode", unique("D"))).expect(403);
        get("/classes/User/objects", user.token()).expect(403);
        createObject(user.token(), "Role", Map.of("name", unique("role"))).expect(403);
    }

    @Test
    void 볼_수_없는_객체는_연결하거나_하위_클래스로_보이지_않는다() {
        String parent = createClass(admin, null, titleField(admin));
        String child = createClass(admin, parent);
        String reference = createAttribute(admin, "CLASS", Map.of("refClassCode", parent));
        String source = createClass(admin, null, titleField(admin), field("link", reference));
        String visible = id(createObject(admin, parent, Map.of("name", "보임")));
        String hidden = id(createObject(admin, child, Map.of("name", "숨김")));
        TestUser user = createUser(admin, "class:" + parent + " READ", "class:" + source + " READ",
                "class:" + source + " CREATE", "class:" + source + " UPDATE");

        assertThat(get("/classes/" + parent + "/objects", user.token()).expect(200).get("total").intValue()).isOne();
        createObject(user.token(), source, Map.of("name", "a", "link", visible)).expect(201);
        assertThat(createObject(user.token(), source, Map.of("name", "a", "link", hidden)).errorFields())
                .containsExactly("link");
        // 이미 연결된 대상은 볼 권한이 없어도 그대로 둘 수 있다.
        JsonNode linked = createObject(admin, source, Map.of("name", "a", "link", hidden)).expect(201);
        updateObject(user.token(), linked, Map.of("name", "b", "link", hidden)).expect(200);
    }

    @Test
    void 자기보다_큰_권한을_주거나_다루지_못한다() {
        TestUser manager = createUser(admin, "security READ", "security CREATE", "security UPDATE",
                "security DELETE");
        TestUser stronger = createUser(admin, "schema READ");
        String adminId = get("/me", admin).expect(200).get("id").stringValue();
        String adminRole = get("/objects/" + adminId, admin).expect(200).get("values").get("roles").get(0).get("id")
                .stringValue();
        JsonNode self = get("/objects/" + manager.id(), manager.token()).expect(200);

        updateObject(manager.token(), self, Map.of("roles", List.of(manager.roleId(), adminRole))).expect(403);
        put("/roles/" + manager.roleId() + "/grants", manager.token(),
                Map.of("grants", List.of(Map.of("resource", "schema", "action", "READ")))).expect(403);
        put("/roles/" + stronger.roleId() + "/grants", manager.token(), Map.of("grants", List.of())).expect(403);
        post("/users/" + adminId + "/password-reset", manager.token(), null).expect(403);
        post("/users/" + stronger.id() + "/password-reset", manager.token(), null).expect(403);
        JsonNode target = get("/objects/" + stronger.id(), manager.token()).expect(200);
        updateObject(manager.token(), target, Map.of("loginId", unique("stolen"))).expect(403);

        TestUser weaker = createUser(admin);
        updateObject(manager.token(), get("/objects/" + weaker.id(), manager.token()).expect(200),
                Map.of("name", "바꿈")).expect(200);
    }

    @Test
    void 관리자를_없애거나_자신을_중지하지_못한다() {
        String adminId = get("/me", admin).expect(200).get("id").stringValue();
        JsonNode self = get("/objects/" + adminId, admin).expect(200);
        updateObject(admin, self, Map.of("enabled", false)).expect(409);
        updateObject(admin, self, Map.of("roles", List.of())).expect(409);
        delete("/objects/" + adminId + "?version=" + self.get("version").intValue(), admin).expect(409);
        String adminRole = self.get("values").get("roles").get(0).get("id").stringValue();
        put("/roles/" + adminRole + "/grants", admin, Map.of("grants", List.of())).expect(409);
        delete("/objects/" + adminRole + "?version=0", admin).expect(409);
    }

    @Test
    void 알_수_없는_자원이나_전체_권한은_줄_수_없다() {
        TestUser user = createUser(admin);
        for (String resource : List.of("*", "none", "class:None", "class:User")) {
            put("/roles/" + user.roleId() + "/grants", admin,
                    Map.of("grants", List.of(Map.of("resource", resource, "action", "UPDATE")))).expect(400);
        }
        get("/roles/" + user.id() + "/grants", admin).expect(404);
    }

    @Test
    void 사용자를_지우면_계정도_사라진다() {
        TestUser user = createUser(admin);
        int version = get("/objects/" + user.id(), admin).expect(200).get("version").intValue();
        delete("/objects/" + user.id() + "?version=" + version, admin).expect(204);
        get("/me", user.token()).expect(401);
        login(user.loginId(), PASSWORD).expect(401);
    }
}
