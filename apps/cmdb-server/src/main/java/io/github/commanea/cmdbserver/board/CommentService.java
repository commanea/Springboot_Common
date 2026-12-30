package io.github.commanea.cmdbserver.board;

import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import io.github.commanea.cmdbserver.object.ObjectRequest;
import io.github.commanea.cmdbserver.object.ObjectStore;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.value.ReferenceView;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 댓글을 다룬다. 글을 읽을 수 있어야 댓글도 다룰 수 있다. */
@Service
public class CommentService {

    /** 댓글 클래스의 코드. */
    static final String CLASS_CODE = "Comment";
    /** 댓글이 달린 글을 가리키는 항목. */
    static final String POST = "post";

    private static final String CONTENT = "content";
    private static final PageRequest BATCH = new PageRequest(0, 100);

    private final BoardAccess boardAccess;
    private final ObjectStore objectStore;
    private final JsonMapper jsonMapper;

    CommentService(BoardAccess boardAccess, ObjectStore objectStore, JsonMapper jsonMapper) {
        this.boardAccess = boardAccess;
        this.objectStore = objectStore;
        this.jsonMapper = jsonMapper;
    }

    /**
     * 댓글을 오래된 것부터 조회한다.
     *
     * @param postId 글 ID
     * @param page   페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<CommentView> list(String postId, PageRequest page) {
        requireBoardOf(postId);
        PageResponse<ObjectView> found = find(postId, page);
        return PageResponse.of(found.items().stream().map(this::toView).toList(), found.total(), page);
    }

    /**
     * 댓글을 쓴다.
     *
     * @param postId  글 ID
     * @param request 댓글
     * @return 등록한 댓글
     */
    @Transactional
    public CommentView create(String postId, CommentRequest request) {
        boardAccess.check(requireBoardOf(postId).commentable());
        Map<String, JsonNode> values = toValues(request);
        values.put(POST, jsonMapper.valueToTree(postId));
        return toView(objectStore.create(CLASS_CODE, values, Set.of(postId)));
    }

    /**
     * 댓글을 고친다.
     *
     * @param id      댓글 ID
     * @param request 댓글
     * @return 고친 댓글
     */
    @Transactional
    public CommentView update(String id, CommentRequest request) {
        requireChangeable(id, Action.UPDATE);
        return toView(objectStore.update(id, new ObjectRequest(toValues(request), request.version())));
    }

    /**
     * 댓글을 지운다.
     *
     * @param id      댓글 ID
     * @param version 조회할 때 받은 수정 횟수
     */
    @Transactional
    public void delete(String id, int version) {
        requireChangeable(id, Action.DELETE);
        objectStore.delete(id, version);
    }

    /**
     * 글의 댓글을 모두 지운다. 권한은 부르는 쪽에서 확인한다.
     *
     * @param postId 글 ID
     */
    void deleteAll(String postId) {
        List<ObjectView> comments;
        do {
            comments = find(postId, BATCH).items();
            comments.forEach(comment -> objectStore.delete(comment.id(), comment.version()));
        } while (!comments.isEmpty());
    }

    private PageResponse<ObjectView> find(String postId, PageRequest page) {
        return objectStore.search(CLASS_CODE, ciClass -> true, field -> true, null,
                List.of(POST + ":eq:" + postId), "createdAt", page);
    }

    private Board requireBoardOf(String postId) {
        return boardAccess.requireBoard(
                PostService.boardId(boardAccess.requireObject(PostService.CLASS_CODE, postId)));
    }

    private void requireChangeable(String id, Action action) {
        ObjectView comment = boardAccess.requireObject(CLASS_CODE, id);
        requireBoardOf(((ReferenceView) comment.values().get(POST)).id());
        boardAccess.check(boardAccess.canChange(comment, action));
    }

    private Map<String, JsonNode> toValues(CommentRequest request) {
        Map<String, JsonNode> values = new LinkedHashMap<>();
        values.put(CONTENT, jsonMapper.valueToTree(request.content()));
        return values;
    }

    private CommentView toView(ObjectView comment) {
        return new CommentView(comment.id(), comment.name(), comment.createdByName(), comment.createdAt(),
                comment.version(), boardAccess.canChange(comment, Action.UPDATE),
                boardAccess.canChange(comment, Action.DELETE));
    }
}
