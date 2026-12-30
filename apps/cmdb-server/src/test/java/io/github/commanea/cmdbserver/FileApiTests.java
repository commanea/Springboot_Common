package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.commanea.cmdbserver.file.FileService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

/** 파일의 테스트. */
class FileApiTests extends ApiTestSupport {

    @Autowired
    private FileService fileService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String admin;
    private String classCode;

    @BeforeEach
    void setUp() {
        admin = adminToken();
        classCode = createClass(admin, null, titleField(admin),
                field("files", attributeId(admin, "file"), "multiple"));
    }

    @Test
    void 올린_파일을_객체에_붙이고_내려받는다() throws Exception {
        String fileId = id(upload(admin, "../한글 이름.txt", "내용"));
        JsonNode object = createObject(admin, classCode, Map.of("name", "a", "files", List.of(fileId))).expect(201);
        JsonNode file = object.get("values").get("files").get(0);
        assertThat(file.get("name").stringValue()).isEqualTo("한글 이름.txt");
        assertThat(file.get("size").intValue()).isEqualTo(6);

        MockHttpServletResponse response = download(admin, fileId);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo("내용");
        assertThat(response.getHeader("Content-Disposition")).startsWith("attachment");
        assertThat(response.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");

        // 다른 객체에는 붙지 않고, 같은 객체를 다시 저장하는 것은 된다.
        assertThat(createObject(admin, classCode, Map.of("name", "b", "files", List.of(fileId))).errorFields())
                .containsExactly("files");
        updateObject(admin, object, Map.of("files", List.of(fileId))).expect(200);
    }

    @Test
    void 남의_파일은_받거나_붙이지_못한다() throws Exception {
        TestUser user = createUser(admin, "class:" + classCode + " CREATE", "class:" + classCode + " READ");
        TestUser stranger = createUser(admin);
        String fileId = id(upload(admin, "a.txt", "비밀"));
        assertThat(download(user.token(), fileId).getStatus()).isEqualTo(404);
        assertThat(createObject(user.token(), classCode, Map.of("name", "a", "files", List.of(fileId)))
                .errorFields()).containsExactly("files");

        createObject(admin, classCode, Map.of("name", "a", "files", List.of(fileId))).expect(201);
        assertThat(download(user.token(), fileId).getStatus()).isEqualTo(200);
        assertThat(download(stranger.token(), fileId).getStatus()).isEqualTo(403);
    }

    @Test
    void 허용하지_않는_파일을_거부한다() throws Exception {
        for (String name : List.of("a.exe", "a.html", "a.svg", "noextension", "a.txt.jsp")) {
            upload(admin, name, "x").expect(400);
        }
        upload(admin, "fake.png", "<script>").expect(400);
        upload(admin, "empty.txt", "").expect(400);
    }

    @Test
    void 오래_붙지_않은_파일만_지운다() throws Exception {
        String orphan = id(upload(admin, "a.txt", "1"));
        String recent = id(upload(admin, "b.txt", "2"));
        String removed = id(upload(admin, "c.txt", "3"));
        String attached = id(upload(admin, "d.txt", "4"));
        JsonNode object = createObject(admin, classCode, Map.of("name", "a", "files", List.of(removed, attached)))
                .expect(201);
        updateObject(admin, object, Map.of("files", List.of(attached))).expect(200);
        LocalDateTime old = LocalDateTime.ofInstant(Instant.now().minusSeconds(90_000), ZoneOffset.UTC);
        for (String id : List.of(orphan, removed, attached)) {
            jdbcTemplate.update("UPDATE cm_file SET created_at = ? WHERE id = ?", old, id);
        }
        fileService.deleteOrphans();
        assertThat(download(admin, orphan).getStatus()).isEqualTo(404);
        assertThat(download(admin, removed).getStatus()).isEqualTo(404);
        assertThat(download(admin, recent).getStatus()).isEqualTo(200);
        assertThat(download(admin, attached).getStatus()).isEqualTo(200);
    }

    private Response upload(String token, String name, String content) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", name, "text/html",
                content.getBytes(StandardCharsets.UTF_8));
        return toResponse(mockMvc.perform(MockMvcRequestBuilders.multipart("/api/v1/files").file(file)
                .header("Authorization", "Bearer " + token)).andReturn().getResponse());
    }

    private MockHttpServletResponse download(String token, String fileId) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get("/api/v1/files/" + fileId + "/content")
                .header("Authorization", "Bearer " + token)).andReturn().getResponse();
    }
}
