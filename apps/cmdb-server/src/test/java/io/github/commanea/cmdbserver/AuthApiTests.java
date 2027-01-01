package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 로그인, 세션, 비밀번호의 테스트. */
class AuthApiTests extends ApiTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void 토큰이_없거나_틀리면_거부한다() {
        assertThat(get("/classes", null).expect(401).get("code").stringValue()).isEqualTo("UNAUTHENTICATED");
        get("/classes", "a.b.c").expect(401);
        get("/unknown", null).expect(401);
    }

    @Test
    void 없는_계정과_틀린_비밀번호를_구분하지_않는다() {
        adminToken();
        String unknown = login(unique("none"), "Wrong-Pass-1").expect(401).toString();
        String wrong = login("admin", "Wrong-Pass-1").expect(401).toString();
        assertThat(unknown).isEqualTo(wrong);
    }

    @Test
    void 로그인_ID는_대소문자와_공백을_가리지_않는다() {
        adminToken();
        login(" ADMIN ", PASSWORD).expect(200);
    }

    @Test
    void 다섯_번_틀리면_맞는_비밀번호도_거부한다() {
        TestUser user = createUser(adminToken());
        for (int i = 0; i < 5; i++) {
            login(user.loginId(), "Wrong-Pass-1").expect(401);
        }
        login(user.loginId(), PASSWORD).expect(401);
    }

    @Test
    void 임시_비밀번호로는_비밀번호만_바꿀_수_있다() {
        String admin = adminToken();
        TestUser user = createUser(admin, "schema READ");
        String temporary = post("/users/" + user.id() + "/password-reset", admin, null).expect(200)
                .get("temporaryPassword").stringValue();
        get("/me", user.token()).expect(401);
        login(user.loginId(), PASSWORD).expect(401);

        String token = token(login(user.loginId(), temporary));
        assertThat(get("/me", token).expect(200).get("mustChangePassword").booleanValue()).isTrue();
        assertThat(get("/attributes", token).expect(403).get("code").stringValue())
                .isEqualTo("PASSWORD_CHANGE_REQUIRED");
        assertThat(changePassword(token, temporary, PASSWORD).errorFields()).containsExactly("newPassword");
        changePassword(token, temporary, "Another-Test-3").expect(204);
        get("/me", token).expect(401);
        get("/attributes", token(login(user.loginId(), "Another-Test-3"))).expect(200);
    }

    @Test
    void 약한_비밀번호를_거부한다() {
        TestUser user = createUser(adminToken());
        for (String weak : List.of("Short-1", "alllowercase1", user.loginId() + "-A1", "가".repeat(30) + "Aa1-")) {
            assertThat(changePassword(user.token(), PASSWORD, weak).errorFields()).containsExactly("newPassword");
        }
        assertThat(changePassword(user.token(), "Wrong-Pass-1", "Another-Test-3").errorFields())
                .containsExactly("currentPassword");
    }

    @Test
    void 리프레시_토큰은_쓸_때마다_바뀌고_재사용하면_세션을_끊는다() throws Exception {
        TestUser user = createUser(adminToken());
        Cookie first = loginCookie(user.loginId());
        assertThat(first.isHttpOnly()).isTrue();
        assertThat(first.getSecure()).isTrue();
        assertThat(first.getAttribute("SameSite")).isEqualTo("Strict");

        MockHttpServletResponse refreshed = auth("refresh", first);
        String token = token(toResponse(refreshed));
        Cookie second = refreshed.getCookie("cmdb_refresh");
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        // 여러 탭이 동시에 쓴 경우는 새 쿠키 없이 받아 준다.
        MockHttpServletResponse concurrent = auth("refresh", first);
        assertThat(concurrent.getStatus()).isEqualTo(200);
        assertThat(concurrent.getCookie("cmdb_refresh")).isNull();
        get("/me", token).expect(200);

        String sessionId = first.getValue().split("\\.")[0];
        jdbcTemplate.update("UPDATE sys_login_session SET rotated_at = created_at - INTERVAL '1' DAY WHERE id = ?",
                sessionId);
        assertThat(auth("refresh", first).getStatus()).isEqualTo(401);
        assertThat(auth("refresh", second).getStatus()).isEqualTo(401);
        get("/me", token).expect(401);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_audit_log WHERE event_type = 'TOKEN_REUSE' AND target_id = ?",
                Integer.class, sessionId)).isOne();
    }

    @Test
    void 로그아웃하면_액세스_토큰도_바로_막힌다() throws Exception {
        TestUser user = createUser(adminToken());
        Cookie cookie = loginCookie(user.loginId());
        String token = token(toResponse(auth("refresh", cookie)));
        assertThat(auth("logout", cookie).getStatus()).isEqualTo(204);
        get("/me", token).expect(401);
    }

    @Test
    void 쿠키를_쓰는_요청은_전용_헤더가_없으면_거부한다() throws Exception {
        TestUser user = createUser(adminToken());
        var request = MockMvcRequestBuilders.post("/api/v1/auth/refresh").cookie(loginCookie(user.loginId()));
        assertThat(mockMvc.perform(request).andReturn().getResponse().getStatus()).isEqualTo(400);
        assertThat(auth("refresh", new Cookie("cmdb_refresh", "broken")).getStatus()).isEqualTo(401);
    }

    @Test
    void 계정을_중지하면_바로_막힌다() {
        String admin = adminToken();
        TestUser user = createUser(admin);
        get("/me", user.token()).expect(200);
        updateObject(admin, get("/objects/" + user.id(), admin).expect(200), Map.of("enabled", false)).expect(200);
        get("/me", user.token()).expect(401);
        login(user.loginId(), PASSWORD).expect(401);
    }

    @Test
    void 메뉴는_권한이_있는_것만_보인다() {
        String admin = adminToken();
        assertThat(get("/me/menus", admin).expect(200).findValuesAsString("name"))
                .contains("시스템 관리", "사용자", "개체유형");
        TestUser user = createUser(admin, "class:Department READ");
        assertThat(get("/me/menus", user.token()).expect(200).findValuesAsString("name"))
                .containsExactlyInAnyOrder("게시판", "시스템 관리", "부서");
        assertThat(get("/codes/POSITION", user.token()).expect(200).findValuesAsString("name"))
                .startsWith("사원", "대리");
    }

    private Cookie loginCookie(String loginId) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsBytes(Map.of("loginId", loginId, "password", PASSWORD))))
                .andReturn().getResponse().getCookie("cmdb_refresh");
    }

    private MockHttpServletResponse auth(String action, Cookie cookie) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/" + action).cookie(cookie)
                .header("X-Requested-With", "test")).andReturn().getResponse();
    }
}
