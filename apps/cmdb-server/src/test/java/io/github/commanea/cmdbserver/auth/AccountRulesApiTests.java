package io.github.commanea.cmdbserver.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.commanea.cmdbserver.ApiTestSupport;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditRetention;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 비밀번호 만료, 오래 쓰지 않은 계정, 관리자의 접속 주소, 감사 기록 보관 기간의 테스트. */
@TestPropertySource(properties = {"cmdb.security.password-max-days=90", "cmdb.security.dormant-days=180",
        "cmdb.security.admin-allowed-ips=127.0.0.1,10.1.0.0/16", "cmdb.audit.retention-days=365"})
class AccountRulesApiTests extends ApiTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AuditRetention auditRetention;

    private String admin;

    @BeforeEach
    void setUp() {
        admin = adminToken();
    }

    private void age(TestUser user, int days) {
        Timestamp time = Timestamp.from(Instant.now().minus(Duration.ofDays(days)));
        jdbcTemplate.update("UPDATE sys_credential SET changed_at = ?, last_login_at = ? WHERE user_id = ?", time, time,
                user.id());
    }

    private Response callFrom(String ip, String path, String token) throws Exception {
        return toResponse(mockMvc.perform(MockMvcRequestBuilders.get("/api/v1" + path)
                .header("Authorization", "Bearer " + token).with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })).andReturn().getResponse());
    }

    private Response loginFrom(String ip, String loginId) throws Exception {
        return toResponse(mockMvc.perform(MockMvcRequestBuilders.post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsBytes(Map.of("loginId", loginId, "password", PASSWORD)))
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })).andReturn().getResponse());
    }

    @Test
    void 기간이_지난_비밀번호는_바꿔야_한다() {
        TestUser user = createUser(admin);
        age(user, 91);
        String token = token(login(user.loginId(), PASSWORD));
        assertThat(get("/me", token).expect(200).get("mustChangePassword").booleanValue()).isTrue();
        assertThat(get("/dashboard", token).expect(403).get("code").stringValue())
                .isEqualTo("PASSWORD_CHANGE_REQUIRED");
        changePassword(token, PASSWORD, "Another-Pass-2027").expect(204);
        get("/dashboard", token(login(user.loginId(), "Another-Pass-2027"))).expect(200);
    }

    @Test
    void 오래_쓰지_않은_계정은_비밀번호를_발급해야_풀린다() {
        TestUser user = createUser(admin);
        age(user, 181);
        login(user.loginId(), PASSWORD).expect(401);
        String path = "/users/" + user.id();
        assertThat(get(path + "/account", admin).expect(200).get("dormant").booleanValue()).isTrue();
        String temporary = post(path + "/password-reset", admin, null).expect(200).get("temporaryPassword")
                .stringValue();
        assertThat(get(path + "/account", admin).expect(200).get("dormant").booleanValue()).isFalse();
        login(user.loginId(), temporary).expect(200);
    }

    @Test
    void 관리자는_허용한_주소에서만_접속한다() throws Exception {
        TestUser auditor = createUser(admin, "audit READ");
        TestUser member = createUser(admin);
        assertThat(loginFrom("192.0.2.7", auditor.loginId()).expect(403).get("code").stringValue())
                .isEqualTo("ADDRESS_NOT_ALLOWED");
        loginFrom("10.1.2.3", auditor.loginId()).expect(200);
        loginFrom("192.0.2.7", member.loginId()).expect(200);

        assertThat(callFrom("192.0.2.7", "/audit-logs", auditor.token()).expect(403).get("code").stringValue())
                .isEqualTo("ADDRESS_NOT_ALLOWED");
        callFrom("192.0.2.7", "/me", auditor.token()).expect(403);
        callFrom("10.1.2.3", "/audit-logs", auditor.token()).expect(200);
        callFrom("192.0.2.7", "/me", member.token()).expect(200);
    }

    @Test
    void 보관_기간이_지난_감사_기록만_지운다() {
        TestUser user = createUser(admin);
        String count = "SELECT COUNT(*) FROM sys_audit_log WHERE actor_id = ?";
        Integer before = jdbcTemplate.queryForObject(count, Integer.class, user.id());
        assertThat(before).isPositive();
        jdbcTemplate.update("UPDATE sys_audit_log SET occurred_at = ? WHERE actor_id = ? AND event_type = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(366))), user.id(), AuditEvent.LOGIN.name());
        auditRetention.deleteExpired();
        assertThat(jdbcTemplate.queryForObject(count, Integer.class, user.id())).isPositive().isLessThan(before);
    }
}
