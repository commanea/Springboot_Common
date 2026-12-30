package io.github.commanea.cmdbserver.board;

import java.time.Instant;

/**
 * 댓글의 응답 형식.
 *
 * @param id         ID
 * @param content    내용
 * @param authorName 작성자. 계정이 삭제되었으면 {@code null}
 * @param createdAt  등록 시각
 * @param version    수정 횟수. 0보다 크면 고친 댓글이다
 * @param editable   고칠 수 있는지 여부
 * @param deletable  지울 수 있는지 여부
 */
record CommentView(String id, String content, String authorName, Instant createdAt, int version, boolean editable,
        boolean deletable) {
}
