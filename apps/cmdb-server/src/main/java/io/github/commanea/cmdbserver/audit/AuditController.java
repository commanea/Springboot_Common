package io.github.commanea.cmdbserver.audit;

import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneId;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 감사 기록 API. */
@RestController
class AuditController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final AuditQueryService auditQueryService;
    private final AuditExportService auditExportService;

    AuditController(AuditQueryService auditQueryService, AuditExportService auditExportService) {
        this.auditQueryService = auditQueryService;
        this.auditExportService = auditExportService;
    }

    /** 감사 기록을 최근 것부터 조회한다. */
    @GetMapping("/api/v1/audit-logs")
    PageResponse<AuditView> search(@RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to, @RequestParam(required = false) AuditEvent event,
            @RequestParam(required = false) Boolean success, @RequestParam(required = false) String keyword,
            @Valid PageRequest page) {
        return auditQueryService.search(from, to, event, success, keyword, page);
    }

    /** 조건에 맞는 감사 기록을 엑셀 파일로 내보낸다. 50,000건까지이다. */
    @GetMapping("/api/v1/audit-logs/excel")
    ResponseEntity<byte[]> export(@RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to, @RequestParam(required = false) AuditEvent event,
            @RequestParam(required = false) Boolean success, @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "UTC") ZoneId zone) {
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename("감사기록.xlsx", StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(auditExportService.export(from, to, event, success, keyword, zone));
    }
}
