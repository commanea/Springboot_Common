package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 실제 DB와 보안 설정으로 API를 부르는 테스트의 공통 기능. 같은 DB를 함께 쓰므로 코드에 {@link #unique}를 붙인다. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class ApiTestSupport {

    /** 테스트에서 쓰는 사용자의 비밀번호. */
    protected static final String PASSWORD = "Changed-Test-2";

    private static final String INITIAL_PASSWORD = "Initial-Test-1";
    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final String RUN = Long.toString(System.currentTimeMillis(), 36);

    /** 요청을 보내는 도구. */
    @Autowired
    protected MockMvc mockMvc;

    /** JSON 변환기. */
    @Autowired
    protected JsonMapper jsonMapper;

    /**
     * API의 응답.
     *
     * @param status HTTP 상태
     * @param body   본문
     */
    public record Response(int status, JsonNode body) {

        /**
         * 상태를 확인한다.
         *
         * @param expected 기대하는 상태
         * @return 본문
         */
        public JsonNode expect(int expected) {
            assertThat(status).as("응답: %s", body).isEqualTo(expected);
            return body;
        }

        /**
         * 항목별 오류가 있는 필드를 꺼낸다.
         *
         * @return 필드 이름
         */
        public List<String> errorFields() {
            return expect(400).get("errors").valueStream().map(error -> error.get("field").stringValue()).toList();
        }
    }

    /**
     * 겹치지 않는 이름을 만든다.
     *
     * @param prefix 앞부분
     * @return 이름
     */
    protected static String unique(String prefix) {
        return prefix + RUN + "x" + SEQUENCE.incrementAndGet();
    }

    /**
     * API를 부른다.
     *
     * @param method HTTP 메서드
     * @param path   {@code /api/v1} 뒤의 경로
     * @param token  액세스 토큰. 없으면 {@code null}
     * @param body   본문. 없으면 {@code null}
     * @return 응답
     */
    protected Response call(HttpMethod method, String path, String token, Object body) {
        var request = MockMvcRequestBuilders.request(method, java.net.URI.create("/api/v1" + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(jsonMapper.writeValueAsBytes(body));
        }
        try {
            return toResponse(mockMvc.perform(request).andReturn().getResponse());
        } catch (Exception e) {
            throw new AssertionError(e);
        }
    }

    /**
     * 응답을 읽기 쉬운 형식으로 바꾼다.
     *
     * @param response 응답
     * @return 상태와 본문
     */
    protected Response toResponse(MockHttpServletResponse response) {
        String body = new String(response.getContentAsByteArray(), StandardCharsets.UTF_8);
        return new Response(response.getStatus(), body.isEmpty() ? null : jsonMapper.readTree(body));
    }

    protected Response get(String path, String token) {
        return call(HttpMethod.GET, path, token, null);
    }

    protected Response post(String path, String token, Object body) {
        return call(HttpMethod.POST, path, token, body);
    }

    protected Response put(String path, String token, Object body) {
        return call(HttpMethod.PUT, path, token, body);
    }

    protected Response delete(String path, String token) {
        return call(HttpMethod.DELETE, path, token, null);
    }

    /**
     * 로그인을 시도한다.
     *
     * @param loginId  로그인 ID
     * @param password 비밀번호
     * @return 응답
     */
    protected Response login(String loginId, String password) {
        return post("/auth/login", null, Map.of("loginId", loginId, "password", password));
    }

    /**
     * 관리자로 로그인한다. 처음이면 비밀번호를 바꾼다.
     *
     * @return 액세스 토큰
     */
    protected String adminToken() {
        Response response = login("admin", PASSWORD);
        if (response.status() != 200) {
            changePassword(token(login("admin", INITIAL_PASSWORD)), INITIAL_PASSWORD, PASSWORD).expect(204);
            response = login("admin", PASSWORD);
        }
        return token(response);
    }

    protected Response changePassword(String token, String current, String changed) {
        return post("/me/password", token, Map.of("currentPassword", current, "newPassword", changed));
    }

    protected static String token(Response response) {
        return response.expect(200).get("accessToken").stringValue();
    }

    /**
     * 역할과 사용자를 만들고 로그인할 수 있게 한다.
     *
     * @param admin  관리자 토큰
     * @param grants {@code 자원 동작} 형식의 권한
     * @return 만든 사용자
     */
    protected TestUser createUser(String admin, String... grants) {
        String roleId = id(createObject(admin, "Role", Map.of("name", unique("role"))));
        List<Map<String, String>> grantList = java.util.Arrays.stream(grants).map(grant -> grant.split(" "))
                .map(parts -> Map.of("resource", parts[0], "action", parts[1])).toList();
        put("/roles/" + roleId + "/grants", admin, Map.of("grants", grantList)).expect(200);
        String loginId = unique("user");
        String userId = id(createObject(admin, "User",
                Map.of("name", loginId, "loginId", loginId, "roles", List.of(roleId), "enabled", true)));
        String temporary = post("/users/" + userId + "/password-reset", admin, null).expect(200)
                .get("temporaryPassword").stringValue();
        changePassword(token(login(loginId, temporary)), temporary, PASSWORD).expect(204);
        return new TestUser(userId, loginId, roleId, token(login(loginId, PASSWORD)));
    }

    /**
     * 테스트에서 만든 사용자.
     *
     * @param id      사용자 ID
     * @param loginId 로그인 ID
     * @param roleId  역할 ID
     * @param token   액세스 토큰
     */
    public record TestUser(String id, String loginId, String roleId, String token) {
    }

    protected Response createObject(String token, String classCode, Map<String, ?> values) {
        return post("/classes/" + classCode + "/objects", token, Map.of("values", values));
    }

    protected Response updateObject(String token, JsonNode object, Map<String, ?> values) {
        return put("/objects/" + object.get("id").stringValue(), token,
                Map.of("values", values, "version", object.get("version").intValue()));
    }

    protected static String id(Response created) {
        return created.expect(201).get("id").stringValue();
    }

    /**
     * 시스템 속성의 ID를 찾는다.
     *
     * @param token 토큰
     * @param code  속성 코드
     * @return ID
     */
    protected String attributeId(String token, String code) {
        return get("/attributes?size=100&keyword=" + code, token).expect(200).get("items").valueStream()
                .filter(attribute -> attribute.get("code").stringValue().equals(code)).findFirst().orElseThrow()
                .get("id").stringValue();
    }

    protected String createAttribute(String token, String type, Map<String, ?> constraints) {
        Map<String, Object> body = new HashMap<>(Map.of("code", unique("attr"), "name", "속성", "dataType", type));
        body.putAll(constraints);
        return id(post("/attributes", token, body));
    }

    /**
     * 항목의 요청을 만든다.
     *
     * @param code        코드
     * @param attributeId 속성 ID
     * @param flags       켤 옵션
     * @return 요청
     */
    protected static Map<String, Object> field(String code, String attributeId, String... flags) {
        Map<String, Object> field = new HashMap<>(Map.of("code", code, "name", code, "attributeId", attributeId));
        for (String flag : List.of("title", "required", "unique", "multiple", "searchable", "listed",
                "restricted")) {
            field.put(flag, List.of(flags).contains(flag));
        }
        return field;
    }

    protected Map<String, Object> titleField(String token) {
        return field("name", attributeId(token, "text"), "title", "required", "searchable", "listed");
    }

    protected static Map<String, Object> classBody(String code, String parent, List<Map<String, Object>> fields) {
        Map<String, Object> body = new HashMap<>(Map.of("code", code, "name", code, "abstractClass", false,
                "sortOrder", 0, "fields", fields, "version", 0));
        body.put("parentCode", parent);
        return body;
    }

    /**
     * 클래스를 만든다.
     *
     * @param token  토큰
     * @param parent 상위 클래스. 없으면 {@code null}
     * @param fields 항목
     * @return 클래스 코드
     */
    @SafeVarargs
    protected final String createClass(String token, String parent, Map<String, Object>... fields) {
        String code = unique("Class");
        post("/classes", token, classBody(code, parent, List.of(fields))).expect(201);
        return code;
    }

    protected Response upload(String token, String name, String content) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", name, "text/html",
                content.getBytes(StandardCharsets.UTF_8));
        return toResponse(mockMvc.perform(MockMvcRequestBuilders.multipart("/api/v1/files").file(file)
                .header("Authorization", "Bearer " + token)).andReturn().getResponse());
    }

    protected MockHttpServletResponse download(String token, String fileId) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/files/" + fileId + "/content")
                .header("Authorization", "Bearer " + token)).andReturn().getResponse();
    }

    protected static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
