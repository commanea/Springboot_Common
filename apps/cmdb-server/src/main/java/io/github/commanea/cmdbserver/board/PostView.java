package io.github.commanea.cmdbserver.board;

import io.github.commanea.cmdbserver.object.value.FileView;
import java.time.Instant;
import java.util.List;

/**
 * 글 하나의 응답 형식.
 *
 * @param id         ID
 * @param board      게시판
 * @param title      제목
 * @param content    정화한 본문 HTML
 * @param notice     공지 여부
 * @param files      첨부
 * @param authorName 작성자. 계정이 삭제되었으면 {@code null}
 * @param createdAt  등록 시각
 * @param updatedAt  마지막 수정 시각
 * @param version    수정 횟수
 * @param views      읽은 사람의 수
 * @param editable   고칠 수 있는지 여부
 * @param deletable  지울 수 있는지 여부
 */
record PostView(String id, BoardView board, String title, String content, boolean notice, List<FileView> files,
        String authorName, Instant createdAt, Instant updatedAt, int version, long views, boolean editable,
        boolean deletable) {
}
