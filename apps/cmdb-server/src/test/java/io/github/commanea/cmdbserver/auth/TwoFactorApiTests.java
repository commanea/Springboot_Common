package io.github.commanea.cmdbserver.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.commanea.cmdbserver.ApiTestSupport;
import io.github.commanea.cmdbserver.CapturedMails;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

/** 2단계 인증, 메일로 비밀번호 재설정, 지표의 테스트. */
class TwoFactorApiTests extends ApiTestSupport {

    private static final String NEW_PASSWORD = "Another-Pass-3";

    @Autowired
    private CapturedMails mails;

    private String admin;
    private TestUser user;
    private String email;

    @BeforeEach
    void setUp() {
        admin = adminToken();
        user = createUser(admin);
        email = user.loginId() + "@example.com";
        updateObject(admin, get("/objects/" + user.id(), admin).expect(200), Map.of("email", email)).expect(200);
    }

    private static byte[] decode(String base32) {
        java.math.BigInteger bits = java.math.BigInteger.ZERO;
        for (char c : base32.toCharArray()) {
            bits = bits.shiftLeft(5).or(java.math.BigInteger.valueOf("ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c)));
        }
        byte[] bytes = bits.toByteArray();
        byte[] result = new byte[base32.length() * 5 / 8];
        int size = Math.min(bytes.length, result.length);
        System.arraycopy(bytes, bytes.length - size, result, result.length - size, size);
        return result;
    }

    /** 켤 때 쓴 구간을 기억해, 시험하는 동안 30초 구간이 바뀌어도 같은 코드를 만든다. */
    private record Enabled(byte[] secret, long step, List<String> recoveryCodes) {

        private String usedCode() {
            return Totp.code(secret, step);
        }

        private String nextCode() {
            return Totp.code(secret, step + 1);
        }
    }

    private Enabled enable() {
        JsonNode setup = post("/me/two-factor", user.token(), Map.of("password", PASSWORD)).expect(200);
        assertThat(setup.get("uri").stringValue()).startsWith("otpauth://totp/CMDB%3A" + user.loginId());
        byte[] secret = decode(setup.get("secret").stringValue());
        long step = Instant.now().getEpochSecond() / 30;
        JsonNode codes = post("/me/two-factor/confirm", user.token(), Map.of("code", Totp.code(secret, step))).expect(200);
        return new Enabled(secret, step,
                codes.get("recoveryCodes").valueStream().map(JsonNode::stringValue).toList());
    }

    private Response complete(JsonNode login, String code) {
        return post("/auth/two-factor", null,
                Map.of("challenge", login.get("challenge").stringValue(), "code", code));
    }

    private static <T> T await(Supplier<List<T>> supplier) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            List<T> found = supplier.get();
            if (!found.isEmpty()) {
                return found.get(found.size() - 1);
            }
            Thread.sleep(50);
        }
        throw new AssertionError("시간 안에 도착하지 않았습니다.");
    }

    @Test
    void 켜면_로그인할_때_코드가_필요하다() {
        Enabled enabled = enable();
        assertThat(enabled.recoveryCodes()).hasSize(10).doesNotHaveDuplicates();
        JsonNode login = login(user.loginId(), PASSWORD).expect(200);
        assertThat(login.path("accessToken").isString()).isFalse();
        assertThat(complete(login, "000000").status()).isEqualTo(401);
        assertThat(complete(login, enabled.usedCode()).status()).as("이미 쓴 코드").isEqualTo(401);
        String token = token(complete(login, enabled.nextCode()));
        assertThat(get("/me/two-factor", token).expect(200).get("enabled").booleanValue()).isTrue();
        assertThat(complete(login, enabled.recoveryCodes().get(0)).status()).as("이미 쓴 토큰").isEqualTo(401);
    }

    @Test
    void 복구_코드는_한_번만_쓴다() throws Exception {
        String recovery = enable().recoveryCodes().get(0);
        String token = token(complete(login(user.loginId(), PASSWORD).expect(200), recovery.toLowerCase()));
        assertThat(get("/me/two-factor", token).expect(200).get("recoveryCodesLeft").intValue()).isEqualTo(9);
        assertThat(complete(login(user.loginId(), PASSWORD).expect(200), recovery).status()).isEqualTo(401);
        await(() -> mails.find(email, "복구 코드"));
    }

    @Test
    void 코드를_여러_번_틀리면_계정을_잠근다() throws Exception {
        Enabled enabled = enable();
        for (int i = 0; i < 5; i++) {
            // 비밀번호를 다시 맞혀도 실패 횟수가 지워지지 않아야 한다.
            complete(login(user.loginId(), PASSWORD).expect(200), "abc").expect(401);
        }
        login(user.loginId(), PASSWORD).expect(401);
        assertThat(get("/users/" + user.id() + "/account", admin).expect(200).get("lockedUntil").isString()).isTrue();
        await(() -> mails.find(email, "잠겼습니다"));
        assertThat(enabled.secret()).hasSize(20);
    }

    @Test
    void 켜고_끌_때_비밀번호를_확인한다() {
        post("/me/two-factor", user.token(), Map.of("password", "wrong")).expect(400);
        post("/me/two-factor/confirm", user.token(), Map.of("code", "123456")).expect(409);
        Enabled enabled = enable();
        post("/me/two-factor", user.token(), Map.of("password", PASSWORD)).expect(409);
        post("/me/two-factor/disable", user.token(), Map.of("password", PASSWORD, "code", "111")).expect(400);
        post("/me/two-factor/disable", user.token(), Map.of("password", "wrong", "code", "111")).expect(400);
        post("/me/two-factor/disable", user.token(),
                Map.of("password", PASSWORD, "code", enabled.recoveryCodes().get(1))).expect(204);
        assertThat(token(login(user.loginId(), PASSWORD))).isNotBlank();
        get("/me/two-factor", null).expect(401);
    }

    @Test
    void 관리자가_2단계_인증을_풀어_준다() {
        enable();
        TestUser other = createUser(admin, "security READ");
        delete("/users/" + user.id() + "/two-factor", other.token()).expect(403);
        assertThat(get("/users/" + user.id() + "/account", admin).expect(200).get("twoFactorEnabled").booleanValue())
                .isTrue();
        delete("/users/" + user.id() + "/two-factor", admin).expect(204);
        assertThat(token(login(user.loginId(), PASSWORD))).isNotBlank();
    }

    @Test
    void 메일의_링크로_한_번만_비밀번호를_바꾼다() throws Exception {
        assertThat(get("/auth/options", null).expect(200).get("passwordReset").booleanValue()).isTrue();
        post("/auth/password-reset", null, Map.of("loginId", unique("nobody"))).expect(204);
        post("/auth/password-reset", null, Map.of("loginId", user.loginId().toUpperCase())).expect(204);
        String text = await(() -> mails.find(email, "재설정"));
        assertThat(text).contains("https://cmdb.example.com/password-reset#token=");
        String token = text.replaceAll("(?s).*#token=(\\S+).*", "$1");
        post("/auth/password-reset", null, Map.of("loginId", user.loginId())).expect(204);

        assertThat(post("/auth/password-reset/confirm", null, Map.of("token", token, "newPassword", "short"))
                .errorFields()).containsExactly("newPassword");
        post("/auth/password-reset/confirm", null, Map.of("token", token, "newPassword", PASSWORD)).expect(400);
        post("/auth/password-reset/confirm", null, Map.of("token", token, "newPassword", NEW_PASSWORD)).expect(204);
        post("/auth/password-reset/confirm", null, Map.of("token", token, "newPassword", "Third-Pass-44"))
                .expect(400);
        get("/me", user.token()).expect(401);
        assertThat(token(login(user.loginId(), NEW_PASSWORD))).isNotBlank();
        await(() -> mails.find(email, "비밀번호가 바뀌었습니다"));
        assertThat(mails.find(email, "재설정")).as("1분 안의 요청은 보내지 않는다").hasSize(1);
    }

    @Test
    void 지표는_토큰이_있어야_보인다() throws Exception {
        var plain = mockMvc.perform(MockMvcRequestBuilders.get("/actuator/prometheus")).andReturn().getResponse();
        assertThat(plain.getStatus()).isEqualTo(401);
        var admins = mockMvc.perform(MockMvcRequestBuilders.get("/actuator/prometheus")
                .header("Authorization", "Bearer " + admin)).andReturn().getResponse();
        assertThat(admins.getStatus()).isEqualTo(401);
        var response = mockMvc.perform(MockMvcRequestBuilders.get("/actuator/prometheus")
                .header("Authorization", "Bearer test-metrics-token")).andReturn().getResponse();
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getContentAsString()).contains("cmdb_audit_events_total{event=\"LOGIN\"");
        assertThat(mockMvc.perform(MockMvcRequestBuilders.get("/v3/api-docs")).andReturn().getResponse()
                .getStatus()).as("기본값은 꺼짐").isIn(401, 404);
    }
}
