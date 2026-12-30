package io.github.commanea.cmdbserver.audit;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.common.LikePattern;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 감사 기록을 찾는다. */
@Service
public class AuditQueryService {

    private final AuditMapper auditMapper;
    private final AccessGuard accessGuard;

    AuditQueryService(AuditMapper auditMapper, AccessGuard accessGuard) {
        this.auditMapper = auditMapper;
        this.accessGuard = accessGuard;
    }

    /**
     * 최근 기록부터 찾는다.
     *
     * @param from    이 시각부터. 없으면 {@code null}
     * @param to      이 시각 전까지. 없으면 {@code null}
     * @param event   사건. 없으면 {@code null}
     * @param success 성공 여부. 없으면 {@code null}
     * @param keyword 사용자 이름이나 접속 주소의 일부, 또는 대상의 ID
     * @param page    페이지 조건
     * @return 감사 기록
     */
    @Transactional(readOnly = true)
    public PageResponse<AuditView> search(Instant from, Instant to, AuditEvent event, Boolean success,
            String keyword, PageRequest page) {
        accessGuard.require(Resources.AUDIT, Action.READ);
        String pattern = LikePattern.contains(keyword);
        AuditCriteria criteria = new AuditCriteria(from, to, event, success, pattern,
                pattern == null ? null : keyword.strip(), page.offset(), page.size());
        return PageResponse.of(auditMapper.search(criteria), auditMapper.count(criteria), page);
    }
}
