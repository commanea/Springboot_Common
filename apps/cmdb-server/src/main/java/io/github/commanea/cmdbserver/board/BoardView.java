package io.github.commanea.cmdbserver.board;

/**
 * 게시판의 응답 형식. 요청한 사용자가 할 수 있는 일을 함께 알려 준다.
 *
 * @param id          ID
 * @param name        이름
 * @param description 설명
 * @param enabled     사용 여부
 * @param writable    글을 쓸 수 있는지 여부
 * @param commentable 댓글을 쓸 수 있는지 여부
 * @param attachable  파일을 붙일 수 있는지 여부
 * @param moderator   공지를 지정하고 남의 글을 고칠 수 있는지 여부
 */
record BoardView(String id, String name, String description, boolean enabled, boolean writable, boolean commentable,
        boolean attachable, boolean moderator) {
}
