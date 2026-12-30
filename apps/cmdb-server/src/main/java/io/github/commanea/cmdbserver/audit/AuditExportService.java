package io.github.commanea.cmdbserver.audit;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.springframework.stereotype.Service;

/** 정기 점검에 쓰도록 감사 기록을 엑셀 파일로 만든다. */
@Service
class AuditExportService {

    private static final int MAX_ROWS = 50_000;
    private static final int COLUMN_WIDTH = 20;
    private static final List<String> HEADERS =
            List.of("때", "사건", "결과", "사용자", "사용자 ID", "접속 주소", "대상 종류", "대상", "대상 ID", "내용");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AuditQueryService queryService;
    private final AuditService auditService;

    AuditExportService(AuditQueryService queryService, AuditService auditService) {
        this.queryService = queryService;
        this.auditService = auditService;
    }

    /**
     * 조건에 맞는 기록을 내보낸다. 내보낸 것도 기록에 남는다.
     *
     * @param from    시작. 없으면 {@code null}
     * @param to      끝. 이 시각은 넣지 않는다
     * @param event   사건
     * @param success 성공 여부
     * @param keyword 검색어
     * @param zone    시각을 적을 시간대
     * @return 엑셀 파일
     */
    byte[] export(Instant from, Instant to, AuditEvent event, Boolean success, String keyword, ZoneId zone) {
        PageResponse<AuditView> found = queryService.search(from, to, event, success, keyword,
                new PageRequest(0, MAX_ROWS));
        if (found.total() > MAX_ROWS) {
            throw ApiException.conflict("50,000건까지 내보낼 수 있습니다. 기간을 나누어 주세요.");
        }
        auditService.record(AuditEvent.EXPORT, true, "AuditLog", null, found.total() + "건");
        return write(found.items(), zone);
    }

    private static byte[] write(List<AuditView> logs, ZoneId zone) {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        try (Workbook workbook = new Workbook(content, "cmdb", "1.0")) {
            Worksheet sheet = workbook.newWorksheet("감사 기록");
            for (int column = 0; column < HEADERS.size(); column++) {
                sheet.value(0, column, HEADERS.get(column));
                sheet.style(0, column).bold().set();
                sheet.width(column, COLUMN_WIDTH);
            }
            sheet.freezePane(0, 1);
            for (int i = 0; i < logs.size(); i++) {
                writeRow(sheet, i + 1, logs.get(i), zone);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return content.toByteArray();
    }

    /** 글로만 적으므로 수식으로 해석되지 않는다. */
    private static void writeRow(Worksheet sheet, int row, AuditView entry, ZoneId zone) {
        String[] cells = {TIME.format(entry.occurredAt().atZone(zone)), entry.eventType().label(),
                Boolean.TRUE.equals(entry.success()) ? "성공" : "실패", entry.actorName(), entry.actorId(),
                entry.clientIp(), entry.targetType(), entry.targetName(), entry.targetId(), entry.detail()};
        for (int column = 0; column < cells.length; column++) {
            if (cells[column] != null) {
                sheet.value(row, column, cells[column]);
            }
        }
    }
}
