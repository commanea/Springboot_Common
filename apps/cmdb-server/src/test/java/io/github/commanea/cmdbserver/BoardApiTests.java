package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 게시판, 글, 댓글의 테스트. */
class BoardApiTests extends ApiTestSupport {

    private String admin;
    private String boardId;

    @BeforeEach
    void setUp() {
        admin = adminToken();
        boardId = board(Map.of());
    }

    private String board(Map<String, ?> changes) {
        Map<String, Object> values = new HashMap<>(Map.of("name", unique("board"), "commentable", true,
                "attachable", true, "enabled", true));
        values.putAll(changes);
        return id(createObject(admin, "Board", values));
    }

    private static Map<String, Object> body(String title, String content) {
        return new HashMap<>(Map.of("title", title, "content", content));
    }

    private JsonNode write(String token, String title) {
        return post("/boards/" + boardId + "/posts", token, body(title, "<p>본문</p>")).expect(201);
    }

    private static String text(JsonNode node, String field) {
        return node.get(field).stringValue();
    }

    @Test
    void 처음_실행하면_게시판과_메뉴가_생긴다() {
        TestUser user = createUser(admin);
        JsonNode boards = get("/boards", user.token()).expect(200);
        JsonNode notice = boards.valueStream().filter(node -> text(node, "name").equals("공지사항")).findFirst()
                .orElseThrow();
        assertThat(notice.get("writable").booleanValue()).isFalse();
        assertThat(boards.valueStream().filter(node -> text(node, "name").equals("자유게시판")).findFirst()
                .orElseThrow().get("writable").booleanValue()).isTrue();
        assertThat(get("/me/menus", user.token()).expect(200).toString()).contains("/boards")
                .doesNotContain("/objects/Board");
    }

    @Test
    void 글을_쓰고_작성자만_고치고_지운다() {
        TestUser author = createUser(admin);
        TestUser other = createUser(admin);
        JsonNode post = write(author.token(), "첫 글");
        String path = "/posts/" + text(post, "id");
        assertThat(post.get("editable").booleanValue()).isTrue();
        assertThat(get(path, other.token()).expect(200).get("editable").booleanValue()).isFalse();

        Map<String, Object> changed = body("고친 글", "<p>새 본문</p>");
        changed.put("version", post.get("version").intValue());
        put(path, other.token(), changed).expect(403);
        delete(path + "?version=0", other.token()).expect(403);
        assertThat(text(put(path, author.token(), changed).expect(200), "title")).isEqualTo("고친 글");
        put(path, author.token(), changed).expect(409);
        delete(path + "?version=1", author.token()).expect(204);
        get(path, author.token()).expect(404);
    }

    @Test
    void 관리_권한이_있으면_남의_글을_관리하고_공지로_지정한다() {
        TestUser author = createUser(admin);
        TestUser moderator = createUser(admin, "board READ", "board UPDATE", "board DELETE");
        JsonNode post = write(author.token(), "글");
        String path = "/posts/" + text(post, "id");
        Map<String, Object> notice = body("글", "<p>본문</p>");
        notice.put("notice", true);
        notice.put("version", 0);
        put(path, author.token(), notice).expect(403);
        post("/boards/" + boardId + "/posts", author.token(), notice).expect(403);
        put(path, moderator.token(), notice).expect(200);
        assertThat(get("/boards/" + boardId + "/notices", author.token()).expect(200).size()).isEqualTo(1);
        // 이미 공지인 글은 작성자가 공지를 유지한 채 고칠 수 있다.
        notice.put("version", 1);
        put(path, author.token(), notice).expect(200);
        delete(path + "?version=2", moderator.token()).expect(204);
    }

    @Test
    void 본문에서_위험한_태그를_지운다() {
        String html = "<p onclick=\"x()\">안녕 <strong>세상</strong></p><script>alert(1)</script>"
                + "<img src=x onerror=alert(1)><a href=\"javascript:alert(1)\">a</a>"
                + "<a href=\"https://example.com/\" style=\"color:red\">b</a>";
        JsonNode post = post("/boards/" + boardId + "/posts", admin, body("글", html)).expect(201);
        assertThat(text(post, "content")).isEqualTo("<p>안녕 <strong>세상</strong></p><a>a</a>"
                + "<a href=\"https://example.com/\">b</a>");
        assertThat(post("/boards/" + boardId + "/posts", admin, body("", "<p> </p>")).errorFields())
                .containsExactlyInAnyOrder("title", "content");
    }

    @Test
    void 제목과_본문에서_찾는다() {
        post("/boards/" + boardId + "/posts", admin, body("회의록", "<p>예산 <strong>검토</strong></p>")).expect(201);
        write(admin, "휴가 안내");
        for (String keyword : List.of("회의", "예산 검토")) {
            JsonNode found = get("/boards/" + boardId + "/posts?keyword=" + encode(keyword), admin).expect(200);
            assertThat(found.get("total").intValue()).isEqualTo(1);
            assertThat(text(found.get("items").get(0), "title")).isEqualTo("회의록");
        }
        assertThat(get("/boards/" + boardId + "/posts?keyword=strong", admin).expect(200).get("total").intValue())
                .isZero();
    }

    @Test
    void 역할이_없으면_게시판과_글을_볼_수_없다() throws Exception {
        TestUser member = createUser(admin);
        TestUser stranger = createUser(admin, "class:* READ");
        boardId = board(Map.of("readRoles", List.of(member.roleId())));
        String fileId = id(upload(admin, "a.txt", "비밀"));
        Map<String, Object> request = body("비밀 글", "<p>비밀</p>");
        request.put("files", List.of(fileId));
        String postId = text(post("/boards/" + boardId + "/posts", admin, request).expect(201), "id");
        String commentId = text(post("/posts/" + postId + "/comments", admin, Map.of("content", "비밀 댓글"))
                .expect(201), "id");

        assertThat(get("/boards", stranger.token()).expect(200).toString()).doesNotContain(boardId);
        for (String path : List.of("/boards/" + boardId, "/boards/" + boardId + "/posts",
                "/boards/" + boardId + "/notices", "/posts/" + postId, "/posts/" + postId + "/comments")) {
            get(path, stranger.token()).expect(404);
            get(path, member.token()).expect(200);
        }
        post("/boards/" + boardId + "/posts", stranger.token(), body("a", "<p>a</p>")).expect(404);
        post("/posts/" + postId + "/comments", stranger.token(), Map.of("content", "a")).expect(404);
        put("/comments/" + commentId, stranger.token(), Map.of("content", "a", "version", 0)).expect(404);
        assertThat(download(stranger.token(), fileId).getStatus()).isEqualTo(403);
        assertThat(download(member.token(), fileId).getStatus()).isEqualTo(200);

        // 일반 객체 API로도 볼 수 없다.
        for (String path : List.of("/objects/" + postId, "/objects/" + commentId, "/objects/" + postId + "/history",
                "/classes/Post/objects", "/classes/Comment/objects", "/classes/Board/objects")) {
            get(path, stranger.token()).expect(403);
        }
    }

    @Test
    void 쓸_역할과_사용_여부를_지킨다() {
        TestUser writer = createUser(admin);
        TestUser reader = createUser(admin);
        boardId = board(Map.of("writeRoles", List.of(writer.roleId())));
        write(writer.token(), "글");
        post("/boards/" + boardId + "/posts", reader.token(), body("a", "<p>a</p>")).expect(403);
        assertThat(get("/boards/" + boardId, reader.token()).expect(200).get("writable").booleanValue()).isFalse();

        JsonNode board = get("/objects/" + boardId, admin).expect(200);
        updateObject(admin, board, Map.of("enabled", false)).expect(200);
        get("/boards/" + boardId, writer.token()).expect(404);
        get("/boards/" + boardId, admin).expect(200);
        // 글이 있는 게시판은 지우지 못한다.
        delete("/objects/" + boardId + "?version=1", admin).expect(409);
    }

    @Test
    void 댓글은_작성자만_고치고_글을_지우면_함께_지운다() {
        TestUser author = createUser(admin);
        TestUser other = createUser(admin);
        String postId = text(write(author.token(), "글"), "id");
        JsonNode comment = post("/posts/" + postId + "/comments", other.token(), Map.of("content", "첫 줄\n둘째 줄"))
                .expect(201);
        assertThat(text(comment, "content")).isEqualTo("첫 줄\n둘째 줄");
        post("/posts/" + postId + "/comments", author.token(), Map.of("content", "답")).expect(201);
        String path = "/comments/" + text(comment, "id");
        put(path, author.token(), Map.of("content", "x", "version", 0)).expect(403);
        put(path, other.token(), Map.of("content", "고침", "version", 0)).expect(200);
        post("/posts/" + postId + "/comments", other.token(), Map.of("content", " ")).expect(400);

        JsonNode comments = get("/posts/" + postId + "/comments", author.token()).expect(200);
        assertThat(comments.get("items").valueStream().map(node -> text(node, "content"))).containsExactly("고침", "답");
        assertThat(get("/boards/" + boardId + "/posts", author.token()).expect(200).get("items").get(0)
                .get("comments").intValue()).isEqualTo(2);

        delete("/posts/" + postId + "?version=0", author.token()).expect(204);
        put(path, other.token(), Map.of("content", "x", "version", 1)).expect(404);
    }

    @Test
    void 조회수는_사람마다_한_번만_센다() {
        TestUser reader = createUser(admin);
        String path = "/posts/" + text(write(admin, "글"), "id");
        get(path, admin).expect(200);
        get(path, reader.token()).expect(200);
        assertThat(get(path, reader.token()).expect(200).get("views").intValue()).isEqualTo(2);
        delete(path + "?version=0", admin).expect(204);
    }

    @Test
    void 댓글과_첨부를_끈_게시판을_지킨다() throws Exception {
        TestUser user = createUser(admin);
        boardId = board(Map.of("commentable", false, "attachable", false));
        String postId = text(write(user.token(), "글"), "id");
        post("/posts/" + postId + "/comments", user.token(), Map.of("content", "a")).expect(403);
        Map<String, Object> request = body("글", "<p>a</p>");
        request.put("files", List.of(id(upload(user.token(), "a.txt", "a"))));
        assertThat(post("/boards/" + boardId + "/posts", user.token(), request).errorFields())
                .containsExactly("files");
    }

    @Test
    void 다른_클래스의_객체를_게시판_API로_다루지_못한다() {
        String department = id(createObject(admin, "Department", Map.of("name", "a", "departmentCode", unique("D"))));
        for (String path : List.of("/boards/", "/posts/")) {
            get(path + department, admin).expect(404);
        }
        delete("/comments/" + department + "?version=0", admin).expect(404);
    }
}
