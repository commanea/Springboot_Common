package io.github.commanea.cmdbserver.board;

import java.time.Clock;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 글을 읽은 사람을 기록한다. 실패해도 읽기에 영향을 주지 않도록 트랜잭션을 따로 쓴다. */
@Component
class PostViewRecorder {

    private final BoardMapper boardMapper;
    private final Clock clock;

    PostViewRecorder(BoardMapper boardMapper, Clock clock) {
        this.boardMapper = boardMapper;
        this.clock = clock;
    }

    /**
     * 처음 읽은 사람이면 기록한다.
     *
     * @param postId 글 ID
     * @param userId 사용자 ID
     */
    @Transactional
    void record(String postId, String userId) {
        if (boardMapper.countView(postId, userId) == 0) {
            boardMapper.insertView(postId, userId, clock.instant());
        }
    }
}
