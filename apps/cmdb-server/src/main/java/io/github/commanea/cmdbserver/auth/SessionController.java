package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 로그인 세션 API. */
@RestController
@RequestMapping("/api/v1")
class SessionController {

    private final SessionService sessionService;
    private final CurrentUserProvider currentUserProvider;

    SessionController(SessionService sessionService, CurrentUserProvider currentUserProvider) {
        this.sessionService = sessionService;
        this.currentUserProvider = currentUserProvider;
    }

    /**
     * 자기 세션의 목록.
     *
     * @param currentId 지금 쓰는 세션의 ID
     * @param items     세션
     */
    record OwnSessions(String currentId, List<SessionView> items) {
    }

    /** 본인의 접속 중인 세션을 조회한다. */
    @GetMapping("/me/sessions")
    OwnSessions own() {
        return new OwnSessions(currentUserProvider.require().sessionId(), sessionService.own());
    }

    /** 지금 쓰는 세션만 남기고 본인의 세션을 모두 끊는다. */
    @DeleteMapping("/me/sessions")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeOthers() {
        sessionService.revokeOthers();
    }

    /** 본인의 세션 하나를 끊는다. */
    @DeleteMapping("/me/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revokeOwn(@PathVariable String id) {
        sessionService.revokeOwn(id);
    }

    /** 접속 중인 모든 세션을 조회한다. */
    @GetMapping("/sessions")
    PageResponse<SessionView> search(@RequestParam(required = false) String userId,
            @RequestParam(required = false) String keyword, @Valid PageRequest page) {
        return sessionService.search(userId, keyword, page);
    }

    /** 다른 사용자의 세션을 끊는다. */
    @DeleteMapping("/sessions/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void revoke(@PathVariable String id) {
        sessionService.revoke(id);
    }
}
