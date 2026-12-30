package io.github.commanea.cmdbserver.board;

import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 게시판, 글, 댓글 API. */
@RestController
@RequestMapping("/api/v1")
class BoardController {

    private final PostService postService;
    private final CommentService commentService;

    BoardController(PostService postService, CommentService commentService) {
        this.postService = postService;
        this.commentService = commentService;
    }

    /** 볼 수 있는 게시판을 조회한다. */
    @GetMapping("/boards")
    List<BoardView> boards() {
        return postService.boards();
    }

    /** 게시판과 할 수 있는 일을 조회한다. */
    @GetMapping("/boards/{id}")
    BoardView board(@PathVariable String id) {
        return postService.board(id);
    }

    /** 게시판의 공지를 조회한다. */
    @GetMapping("/boards/{id}/notices")
    List<PostSummary> notices(@PathVariable String id) {
        return postService.notices(id);
    }

    /** 글을 검색한다. */
    @GetMapping("/boards/{id}/posts")
    PageResponse<PostSummary> posts(@PathVariable String id, @RequestParam(required = false) String keyword,
            @Valid PageRequest page) {
        return postService.search(id, keyword, page);
    }

    /** 글을 쓴다. */
    @PostMapping("/boards/{id}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    PostView createPost(@PathVariable String id, @Valid @RequestBody PostRequest request) {
        return postService.create(id, request);
    }

    /** 글을 읽는다. */
    @GetMapping("/posts/{id}")
    PostView post(@PathVariable String id) {
        return postService.read(id);
    }

    /** 글을 고친다. 작성자와 게시판 관리자만 할 수 있다. */
    @PutMapping("/posts/{id}")
    PostView updatePost(@PathVariable String id, @Valid @RequestBody PostRequest request) {
        return postService.update(id, request);
    }

    /** 글과 댓글을 지운다. */
    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deletePost(@PathVariable String id, @RequestParam int version) {
        postService.delete(id, version);
    }

    /** 댓글을 조회한다. */
    @GetMapping("/posts/{id}/comments")
    PageResponse<CommentView> comments(@PathVariable String id, @Valid PageRequest page) {
        return commentService.list(id, page);
    }

    /** 댓글을 쓴다. */
    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    CommentView createComment(@PathVariable String id, @Valid @RequestBody CommentRequest request) {
        return commentService.create(id, request);
    }

    /** 본인의 댓글을 고친다. */
    @PutMapping("/comments/{id}")
    CommentView updateComment(@PathVariable String id, @Valid @RequestBody CommentRequest request) {
        return commentService.update(id, request);
    }

    /** 댓글을 지운다. */
    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteComment(@PathVariable String id, @RequestParam int version) {
        commentService.delete(id, version);
    }
}
