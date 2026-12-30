package io.github.commanea.cmdbserver.board;

import java.time.Instant;

/**
 * 목록에 보이는 글.
 *
 * @param id         ID
 * @param title      제목
 * @param notice     공지 여부
 * @param authorName 작성자. 계정이 삭제되었으면 {@code null}
 * @param createdAt  등록 시각
 * @param views      읽은 사람의 수
 * @param comments   댓글 수
 * @param files      첨부 수
 */
record PostSummary(String id, String title, boolean notice, String authorName, Instant createdAt, long views,
        long comments, int files) {
}
