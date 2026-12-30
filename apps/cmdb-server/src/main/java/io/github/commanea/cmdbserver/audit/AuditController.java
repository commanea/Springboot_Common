package io.github.commanea.cmdbserver.audit;

import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import jakarta.validation.Valid;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 감사 기록 API. */
@RestController
class AuditController {

    private final AuditQueryService auditQueryService;

    AuditController(AuditQueryService auditQueryService) {
        this.auditQueryService = auditQueryService;
    }

    /** 감사 기록을 최근 것부터 조회한다. */
    @GetMapping("/api/v1/audit-logs")
    PageResponse<AuditView> search(@RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to, @RequestParam(required = false) AuditEvent event,
            @RequestParam(required = false) Boolean success, @RequestParam(required = false) String keyword,
            @Valid PageRequest page) {
        return auditQueryService.search(from, to, event, success, keyword, page);
    }
}
