package io.github.commanea.cmdbserver.board;

import io.github.commanea.cmdbserver.object.ChangeType;
import io.github.commanea.cmdbserver.object.policy.ObjectChange;
import io.github.commanea.cmdbserver.object.policy.ObjectPolicy;
import org.springframework.stereotype.Component;

/** 글을 지울 때 조회 기록도 지운다. */
@Component
class PostPolicy implements ObjectPolicy {

    private final BoardMapper boardMapper;

    PostPolicy(BoardMapper boardMapper) {
        this.boardMapper = boardMapper;
    }

    @Override
    public boolean supports(ObjectChange change) {
        return change.ciClass().code().equals(PostService.CLASS_CODE) && change.type() == ChangeType.DELETE;
    }

    @Override
    public void before(ObjectChange change) {
        boardMapper.deleteViews(change.objectId());
    }
}
