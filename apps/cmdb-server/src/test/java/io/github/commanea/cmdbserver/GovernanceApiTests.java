package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

/** 조회 기록, 감사 기록 내보내기, 되살리기의 테스트. */
class GovernanceApiTests extends ApiTestSupport {

    private String admin;

    @BeforeEach
    void setUp() {
        admin = adminToken();
    }

    private List<JsonNode> logs(String event, String keyword) {
        return get("/audit-logs?size=100&event=" + event + "&keyword=" + keyword, admin).expect(200).get("items")
                .valueStream().toList();
    }

    private static String text(JsonNode node, String field) {
        return node.get(field).stringValue();
    }

    private String upload(String token) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "memo.txt", "text/plain",
                "되살릴 파일".getBytes(StandardCharsets.UTF_8));
        return id(toResponse(mockMvc.perform(MockMvcRequestBuilders.multipart("/api/v1/files").file(file)
                .header("Authorization", "Bearer " + token)).andReturn().getResponse()));
    }

    private MockHttpServletResponse raw(String path, String token) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get("/api/v1" + path)
                .header("Authorization", "Bearer " + token)).andReturn().getResponse();
    }

    private void remove(String token, String id) {
        int version = get("/objects/" + id, token).expect(200).get("version").intValue();
        delete("/objects/" + id + "?version=" + version, token).expect(204);
    }

    @Test
    void 개인정보_클래스의_조회를_남긴다() {
        TestUser viewer = createUser(admin, "class:User READ");
        TestUser target = createUser(admin);
        get("/objects/" + target.id(), viewer.token()).expect(200);
        get("/classes/User/objects?keyword=" + target.loginId(), viewer.token()).expect(200);

        assertThat(logs("VIEW", target.id())).singleElement()
                .satisfies(log -> assertThat(text(log, "actorId")).isEqualTo(viewer.id()));
        assertThat(logs("VIEW", viewer.loginId())).hasSize(2)
                .anySatisfy(log -> assertThat(text(log, "detail")).isEqualTo("목록 1건"));
    }

    @Test
    void 클래스에서_켜면_하위_클래스의_조회도_남긴다() {
        String parent = createClass(admin, null, titleField(admin));
        String child = createClass(admin, parent);
        String object = id(createObject(admin, child, Map.of("name", "a")));
        get("/objects/" + object, admin).expect(200);
        assertThat(logs("VIEW", object)).isEmpty();

        JsonNode current = get("/classes/" + parent, admin).expect(200);
        Map<String, Object> body = new HashMap<>(Map.of("code", parent, "name", parent, "sortOrder", 0,
                "readAudited", true, "version", current.get("definition").get("version").intValue()));
        Map<String, Object> title = titleField(admin);
        title.put("id", text(current.get("fields").get(0), "id"));
        body.put("fields", List.of(title));
        put("/classes/" + parent, admin, body).expect(200);
        get("/objects/" + object, admin).expect(200);
        assertThat(logs("VIEW", object)).hasSize(1);
    }

    @Test
    void 삭제한_객체를_첨부와_이력까지_되살린다() throws Exception {
        String code = createClass(admin, null, titleField(admin), field("tag", attributeId(admin, "text"), "unique"),
                field("price", attributeId(admin, "number")), field("owner", attributeId(admin, "refUser"), "multiple"),
                field("files", attributeId(admin, "file"), "multiple"));
        String me = text(get("/me", admin).expect(200), "id");
        String file = upload(admin);
        JsonNode created = createObject(admin, code, Map.of("name", "되살리기", "tag", "T1", "price", 12.5,
                "owner", List.of(me), "files", List.of(file))).expect(201);
        String id = text(created, "id");
        post("/objects/" + id + "/restore", admin, null).expect(409);
        remove(admin, id);
        assertThat(raw("/files/" + file + "/content", createUser(admin, "class:" + code + " READ").token())
                .getStatus()).isEqualTo(404);

        JsonNode deleted = get("/classes/" + code + "/deleted", admin).expect(200);
        assertThat(deleted.get("total").intValue()).isEqualTo(1);
        assertThat(text(deleted.get("items").get(0), "id")).isEqualTo(id);

        TestUser editor = createUser(admin, "class:" + code + " READ", "class:" + code + " CREATE", "class:User READ");
        JsonNode result = post("/objects/" + id + "/restore", editor.token(), null).expect(200);
        assertThat(result.get("lostFiles").intValue()).isZero();
        assertThat(result.get("object").get("values")).isEqualTo(created.get("values"));
        assertThat(raw("/files/" + file + "/content", editor.token()).getStatus()).isEqualTo(200);
        assertThat(logs("DOWNLOAD", id)).hasSize(1);
        assertThat(logs("RESTORE", id)).hasSize(1);
        assertThat(get("/objects/" + id + "/history", admin).expect(200).get("total").intValue()).isEqualTo(3);
        assertThat(get("/classes/" + code + "/deleted", admin).expect(200).get("total").intValue()).isZero();

        remove(admin, id);
        assertThat(get("/classes/" + code + "/deleted", admin).expect(200).get("total").intValue()).isEqualTo(1);
        createObject(admin, code, Map.of("name", "같은 값", "tag", "T1")).expect(201);
        assertThat(post("/objects/" + id + "/restore", admin, null).errorFields()).containsExactly("tag");
    }

    @Test
    void 되살리려면_등록_권한이_필요하다() {
        String code = createClass(admin, null, titleField(admin));
        String id = id(createObject(admin, code, Map.of("name", "a")));
        remove(admin, id);
        TestUser reader = createUser(admin, "class:" + code + " READ");
        get("/classes/" + code + "/deleted", reader.token()).expect(200);
        post("/objects/" + id + "/restore", reader.token(), null).expect(403);
        get("/classes/" + code + "/deleted", createUser(admin).token()).expect(403);
        post("/objects/none/restore", admin, null).expect(404);
    }

    @Test
    void 감사_기록을_엑셀로_내보낸다() throws Exception {
        TestUser user = createUser(admin);
        login(user.loginId(), "Wrong-Pass-1").expect(401);
        assertThat(raw("/audit-logs/excel", user.token()).getStatus()).isEqualTo(403);
        MockHttpServletResponse response = raw("/audit-logs/excel?zone=Asia/Seoul&event=LOGIN&keyword="
                + user.loginId(), admin);
        assertThat(response.getStatus()).isEqualTo(200);
        try (ReadableWorkbook workbook = new ReadableWorkbook(
                new ByteArrayInputStream(response.getContentAsByteArray()))) {
            var rows = workbook.getFirstSheet().read();
            assertThat(rows.get(0).getCellText(1)).isEqualTo("사건");
            assertThat(rows.stream().skip(1)).allSatisfy(row -> assertThat(row.getCellText(1)).isEqualTo("로그인"))
                    .anySatisfy(row -> assertThat(row.getCellText(2)).isEqualTo("실패"));
        }
        assertThat(logs("EXPORT", "")).anySatisfy(log -> assertThat(text(log, "targetType")).isEqualTo("AuditLog"));
    }

    @Test
    void 요청마다_번호를_돌려준다() throws Exception {
        assertThat(raw("/me", admin).getHeader("X-Request-Id")).hasSize(36);
    }
}
