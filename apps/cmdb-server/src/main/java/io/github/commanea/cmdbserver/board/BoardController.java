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

    @GetMapping("/boards")
    List<BoardView> boards() {
        return postService.boards();
    }

    @GetMapping("/boards/{id}")
    BoardView board(@PathVariable String id) {
        return postService.board(id);
    }

    @GetMapping("/boards/{id}/notices")
    List<PostSummary> notices(@PathVariable String id) {
        return postService.notices(id);
    }

    @GetMapping("/boards/{id}/posts")
    PageResponse<PostSummary> posts(@PathVariable String id, @RequestParam(required = false) String keyword,
            @Valid PageRequest page) {
        return postService.search(id, keyword, page);
    }

    @PostMapping("/boards/{id}/posts")
    @ResponseStatus(HttpStatus.CREATED)
    PostView createPost(@PathVariable String id, @Valid @RequestBody PostRequest request) {
        return postService.create(id, request);
    }

    @GetMapping("/posts/{id}")
    PostView post(@PathVariable String id) {
        return postService.read(id);
    }

    @PutMapping("/posts/{id}")
    PostView updatePost(@PathVariable String id, @Valid @RequestBody PostRequest request) {
        return postService.update(id, request);
    }

    @DeleteMapping("/posts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deletePost(@PathVariable String id, @RequestParam int version) {
        postService.delete(id, version);
    }

    @GetMapping("/posts/{id}/comments")
    PageResponse<CommentView> comments(@PathVariable String id, @Valid PageRequest page) {
        return commentService.list(id, page);
    }

    @PostMapping("/posts/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    CommentView createComment(@PathVariable String id, @Valid @RequestBody CommentRequest request) {
        return commentService.create(id, request);
    }

    @PutMapping("/comments/{id}")
    CommentView updateComment(@PathVariable String id, @Valid @RequestBody CommentRequest request) {
        return commentService.update(id, request);
    }

    @DeleteMapping("/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteComment(@PathVariable String id, @RequestParam int version) {
        commentService.delete(id, version);
    }
}
