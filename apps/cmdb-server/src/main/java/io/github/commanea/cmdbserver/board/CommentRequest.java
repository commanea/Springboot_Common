package io.github.commanea.cmdbserver.board;

/**
 * 댓글의 등록과 수정 요청.
 *
 * @param content 내용
 * @param version 조회할 때 받은 수정 횟수. 수정할 때만 쓴다
 */
record CommentRequest(String content, int version) {
}
