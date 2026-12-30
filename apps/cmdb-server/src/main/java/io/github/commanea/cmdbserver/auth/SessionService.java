package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.LikePattern;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 살아 있는 로그인 세션을 조회하고 끊는다. */
@Service
public class SessionService {

    private static final int MAX_OWN_SESSIONS = 100;

    private final LoginSessionMapper sessionMapper;
    private final GrantMapper grantMapper;
    private final AccessGuard accessGuard;
    private final CurrentUserProvider currentUserProvider;
    private final AuditService auditService;
    private final Clock clock;

    SessionService(LoginSessionMapper sessionMapper, GrantMapper grantMapper, AccessGuard accessGuard,
            CurrentUserProvider currentUserProvider, AuditService auditService, Clock clock) {
        this.sessionMapper = sessionMapper;
        this.grantMapper = grantMapper;
        this.accessGuard = accessGuard;
        this.currentUserProvider = currentUserProvider;
        this.auditService = auditService;
        this.clock = clock;
    }

    /**
     * 자기 세션을 조회한다.
     *
     * @return 최근에 쓴 순서의 세션
     */
    @Transactional(readOnly = true)
    public List<SessionView> own() {
        return sessionMapper.findActive(currentUserProvider.require().id(), null, clock.instant(), 0,
                MAX_OWN_SESSIONS);
    }

    /**
     * 자기 세션 하나를 끊는다.
     *
     * @param sessionId 세션 ID
     */
    @Transactional
    public void revokeOwn(String sessionId) {
        String userId = currentUserProvider.require().id();
        LoginSession session = find(sessionId);
        if (!session.userId().equals(userId)) {
            throw ApiException.notFound();
        }
        revoke(session);
    }

    /** 지금 쓰는 세션을 뺀 자기 세션을 모두 끊는다. */
    @Transactional
    public void revokeOthers() {
        CurrentUser user = currentUserProvider.require();
        sessionMapper.revokeOthers(user.id(), user.sessionId(), clock.instant());
        auditService.record(AuditEvent.SESSION_REVOKE, true, "User", user.id(), "다른 세션 모두");
    }

    /**
     * 모든 사용자의 세션을 찾는다.
     *
     * @param userId  사용자 ID. 없으면 {@code null}
     * @param keyword 사용자 이름이나 접속 주소의 일부
     * @param page    페이지 조건
     * @return 세션
     */
    @Transactional(readOnly = true)
    public PageResponse<SessionView> search(String userId, String keyword, PageRequest page) {
        accessGuard.require(Resources.SECURITY, Action.READ);
        String pattern = LikePattern.contains(keyword);
        Instant now = clock.instant();
        return PageResponse.of(sessionMapper.findActive(userId, pattern, now, page.offset(), page.size()),
                sessionMapper.countActive(userId, pattern, now), page);
    }

    /**
     * 다른 사용자의 세션을 끊는다.
     *
     * @param sessionId 세션 ID
     */
    @Transactional
    public void revoke(String sessionId) {
        accessGuard.require(Resources.SECURITY, Action.UPDATE);
        LoginSession session = find(sessionId);
        accessGuard.requireCovering(grantMapper.findByUser(session.userId()));
        revoke(session);
    }

    private LoginSession find(String sessionId) {
        return sessionMapper.findById(sessionId).filter(session -> session.isActive(clock.instant()))
                .orElseThrow(ApiException::notFound);
    }

    private void revoke(LoginSession session) {
        sessionMapper.revoke(session.id(), clock.instant());
        auditService.record(AuditEvent.SESSION_REVOKE, true, "User", session.userId(), null);
    }
}
