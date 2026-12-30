package io.github.commanea.cmdbserver.board;

import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import io.github.commanea.cmdbserver.object.ObjectRequest;
import io.github.commanea.cmdbserver.object.ObjectStore;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.value.FileView;
import io.github.commanea.cmdbserver.object.value.ReferenceView;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 게시판과 글을 다룬다. 권한은 {@link BoardAccess}로 확인한다. */
@Service
public class PostService {

    /** 글 클래스의 코드. */
    static final String CLASS_CODE = "Post";
    /** 글이 속한 게시판을 가리키는 항목. */
    static final String BOARD = "board";

    private static final String NOTICE = "notice";
    private static final String FILES = "files";
    private static final String NEWEST = "createdAt,desc";
    private static final PageRequest NOTICES = new PageRequest(0, 5);

    private final BoardAccess boardAccess;
    private final ObjectStore objectStore;
    private final BoardMapper boardMapper;
    private final PostViewRecorder viewRecorder;
    private final CommentService commentService;
    private final ClassCatalogLoader catalogLoader;
    private final CurrentUserProvider currentUserProvider;
    private final JsonMapper jsonMapper;

    PostService(BoardAccess boardAccess, ObjectStore objectStore, BoardMapper boardMapper,
            PostViewRecorder viewRecorder, CommentService commentService, ClassCatalogLoader catalogLoader,
            CurrentUserProvider currentUserProvider, JsonMapper jsonMapper) {
        this.boardAccess = boardAccess;
        this.objectStore = objectStore;
        this.boardMapper = boardMapper;
        this.viewRecorder = viewRecorder;
        this.commentService = commentService;
        this.catalogLoader = catalogLoader;
        this.currentUserProvider = currentUserProvider;
        this.jsonMapper = jsonMapper;
    }

    /**
     * 읽을 수 있는 게시판을 조회한다.
     *
     * @return 게시판
     */
    @Transactional(readOnly = true)
    public List<BoardView> boards() {
        return boardAccess.readableBoards().stream().map(this::toView).toList();
    }

    /**
     * 게시판 하나를 조회한다.
     *
     * @param boardId 게시판 ID
     * @return 게시판
     */
    @Transactional(readOnly = true)
    public BoardView board(String boardId) {
        return toView(boardAccess.requireBoard(boardId));
    }

    /**
     * 최근 공지를 조회한다.
     *
     * @param boardId 게시판 ID
     * @return 공지
     */
    @Transactional(readOnly = true)
    public List<PostSummary> notices(String boardId) {
        boardAccess.requireBoard(boardId);
        return summarize(find(null, List.of(inBoard(boardId), NOTICE + ":eq:true"), NOTICES).items());
    }

    /**
     * 글을 최근 것부터 찾는다.
     *
     * @param boardId 게시판 ID
     * @param keyword 제목과 본문에서 찾을 검색어
     * @param page    페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<PostSummary> search(String boardId, String keyword, PageRequest page) {
        boardAccess.requireBoard(boardId);
        PageResponse<ObjectView> found = find(keyword, List.of(inBoard(boardId)), page);
        return PageResponse.of(summarize(found.items()), found.total(), page);
    }

    /**
     * 글을 읽고 조회수를 센다.
     *
     * @param id 글 ID
     * @return 글
     */
    public PostView read(String id) {
        ObjectView post = boardAccess.requireObject(CLASS_CODE, id);
        Board board = boardAccess.requireBoard(boardId(post));
        try {
            viewRecorder.record(id, currentUserProvider.require().id());
        } catch (DataIntegrityViolationException e) {
            // 같은 사람이 동시에 읽었거나 그 사이에 글이 지워졌다. 조회수 때문에 읽기를 실패시키지 않는다.
        }
        return toView(post, board);
    }

    /**
     * 글을 쓴다.
     *
     * @param boardId 게시판 ID
     * @param request 글
     * @return 등록한 글
     */
    @Transactional
    public PostView create(String boardId, PostRequest request) {
        Board board = boardAccess.requireBoard(boardId);
        boardAccess.check(boardAccess.canWrite(board));
        boardAccess.check(!request.notice() || boardAccess.canManage(Action.UPDATE));
        checkFiles(board, request.files(), Set.of());
        Map<String, JsonNode> values = toValues(request);
        values.put(BOARD, jsonMapper.valueToTree(boardId));
        return toView(objectStore.create(CLASS_CODE, values, Set.of(boardId)), board);
    }

    /**
     * 글을 고친다.
     *
     * @param id      글 ID
     * @param request 글
     * @return 고친 글
     */
    @Transactional
    public PostView update(String id, PostRequest request) {
        ObjectView post = boardAccess.requireObject(CLASS_CODE, id);
        Board board = boardAccess.requireBoard(boardId(post));
        boardAccess.check(boardAccess.canChange(post, Action.UPDATE));
        boardAccess.check(request.notice() == isNotice(post) || boardAccess.canManage(Action.UPDATE));
        checkFiles(board, request.files(), files(post).stream().map(FileView::id).collect(Collectors.toSet()));
        return toView(objectStore.update(id, new ObjectRequest(toValues(request), request.version())), board);
    }

    /**
     * 글과 댓글을 지운다.
     *
     * @param id      글 ID
     * @param version 조회할 때 받은 수정 횟수
     */
    @Transactional
    public void delete(String id, int version) {
        ObjectView post = boardAccess.requireObject(CLASS_CODE, id);
        boardAccess.requireBoard(boardId(post));
        boardAccess.check(boardAccess.canChange(post, Action.DELETE));
        commentService.deleteAll(id);
        objectStore.delete(id, version);
    }

    /**
     * 글이 속한 게시판을 알아낸다.
     *
     * @param post 글
     * @return 게시판 ID
     */
    static String boardId(ObjectView post) {
        return ((ReferenceView) post.values().get(BOARD)).id();
    }

    private PageResponse<ObjectView> find(String keyword, List<String> filters, PageRequest page) {
        return objectStore.search(CLASS_CODE, ciClass -> true, field -> true, keyword, filters, NEWEST, page);
    }

    private static String inBoard(String boardId) {
        return BOARD + ":eq:" + boardId;
    }

    private static void checkFiles(Board board, List<String> files, Set<String> linked) {
        if (!board.attachable() && !linked.containsAll(new HashSet<>(files))) {
            throw ApiException.invalid(FILES, "파일을 붙일 수 없는 게시판입니다.");
        }
    }

    private Map<String, JsonNode> toValues(PostRequest request) {
        Map<String, JsonNode> values = new LinkedHashMap<>();
        values.put("title", jsonMapper.valueToTree(request.title()));
        values.put("content", jsonMapper.valueToTree(request.content()));
        values.put(NOTICE, jsonMapper.valueToTree(request.notice()));
        values.put(FILES, jsonMapper.valueToTree(request.files()));
        return values;
    }

    private BoardView toView(Board board) {
        return new BoardView(board.id(), board.name(), board.description(), board.enabled(),
                boardAccess.canWrite(board), board.commentable(), board.attachable(),
                boardAccess.canManage(Action.UPDATE));
    }

    private PostView toView(ObjectView post, Board board) {
        return new PostView(post.id(), toView(board), post.name(), (String) post.values().get("content"),
                isNotice(post), files(post), post.createdByName(), post.createdAt(), post.updatedAt(),
                post.version(), counts(boardMapper.countViews(List.of(post.id()))).getOrDefault(post.id(), 0L),
                boardAccess.canChange(post, Action.UPDATE), boardAccess.canChange(post, Action.DELETE));
    }

    private List<PostSummary> summarize(List<ObjectView> posts) {
        if (posts.isEmpty()) {
            return List.of();
        }
        List<String> ids = posts.stream().map(ObjectView::id).toList();
        Map<String, Long> views = counts(boardMapper.countViews(ids));
        Map<String, Long> comments = counts(boardMapper.countComments(commentPostFieldId(), ids));
        return posts.stream().map(post -> new PostSummary(post.id(), post.name(), isNotice(post),
                post.createdByName(), post.createdAt(), views.getOrDefault(post.id(), 0L),
                comments.getOrDefault(post.id(), 0L), files(post).size())).toList();
    }

    private String commentPostFieldId() {
        ClassCatalog catalog = catalogLoader.load();
        return catalog.fields(catalog.require(CommentService.CLASS_CODE)).stream()
                .filter(field -> field.code().equals(CommentService.POST)).map(ClassField::id).findFirst()
                .orElseThrow();
    }

    private static Map<String, Long> counts(List<BoardMapper.PostCount> rows) {
        return rows.stream().collect(Collectors.toMap(BoardMapper.PostCount::postId, BoardMapper.PostCount::total));
    }

    private static boolean isNotice(ObjectView post) {
        return Boolean.TRUE.equals(post.values().get(NOTICE));
    }

    private static List<FileView> files(ObjectView post) {
        return post.values().get(FILES) instanceof List<?> files
                ? files.stream().map(FileView.class::cast).toList() : List.of();
    }
}
