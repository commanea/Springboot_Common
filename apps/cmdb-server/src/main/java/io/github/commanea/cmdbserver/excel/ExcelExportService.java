package io.github.commanea.cmdbserver.excel;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import io.github.commanea.cmdbserver.object.ObjectService;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 객체의 목록을 엑셀 파일로 만든다. */
@Service
public class ExcelExportService {

    private static final int MAX_ROWS = 10_000;
    private static final int PAGE_SIZE = 100;
    private static final int MAX_SHEET_NAME = 31;
    private static final int COLUMN_WIDTH = 18;

    private final ObjectService objectService;
    private final ClassCatalogLoader catalogLoader;
    private final ReferenceLabelFactory labelFactory;
    private final AccessGuard accessGuard;
    private final AuditService auditService;

    ExcelExportService(ObjectService objectService, ClassCatalogLoader catalogLoader,
            ReferenceLabelFactory labelFactory, AccessGuard accessGuard, AuditService auditService) {
        this.objectService = objectService;
        this.catalogLoader = catalogLoader;
        this.labelFactory = labelFactory;
        this.accessGuard = accessGuard;
        this.auditService = auditService;
    }

    /**
     * 만든 파일.
     *
     * @param name    파일 이름
     * @param content 내용
     */
    public record Export(String name, byte[] content) {
    }

    /**
     * 조건에 맞는 객체를 모두 내보낸다.
     *
     * @param classCode 클래스 코드
     * @param keyword   검색어
     * @param filters   {@code 항목:연산:값} 형식의 조건
     * @param sort      정렬. 생략하면 등록한 순서
     * @param zone      일시를 적을 시간대
     * @return 파일
     */
    @Transactional
    public Export export(String classCode, String keyword, List<String> filters, String sort, ZoneId zone) {
        List<ObjectView> objects = new ArrayList<>();
        PageResponse<ObjectView> page;
        int number = 0;
        do {
            page = objectService.search(classCode, keyword, filters, sort == null ? "createdAt" : sort,
                    new PageRequest(number++, PAGE_SIZE));
            if (page.total() > MAX_ROWS) {
                throw ApiException.conflict(MAX_ROWS + "건까지 내보낼 수 있습니다. 조건을 더해 줄여 주세요.");
            }
            objects.addAll(page.items());
        } while (page.items().size() == PAGE_SIZE);
        auditService.record(AuditEvent.EXPORT, true, classCode, null, objects.size() + "건");
        return write(classCode, objects, zone);
    }

    /**
     * 가져올 때 채워 넣을 수 있게 제목만 있는 파일을 만든다.
     *
     * @param classCode 클래스 코드
     * @return 파일
     */
    @Transactional(readOnly = true)
    public Export template(String classCode) {
        accessGuard.require(catalogLoader.load().require(classCode), Action.READ);
        return write(classCode, List.of(), ZoneId.of("UTC"));
    }

    private Export write(String classCode, List<ObjectView> objects, ZoneId zone) {
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(classCode);
        List<ClassField> fields = catalog.fields(ciClass).stream()
                .filter(field -> accessGuard.can(field, Action.READ)).toList();
        ExcelColumns columns = new ExcelColumns(fields);
        boolean family = catalog.withDescendants(ciClass).size() > 1;
        ReferenceLabels labels = labelFactory.create(catalog);
        ExcelValues values = new ExcelValues(labels, zone);
        List<String> headers = new ArrayList<>(List.of(ExcelColumns.ID, ExcelColumns.VERSION));
        if (family) {
            headers.add(ExcelColumns.CLASS);
        }
        int offset = headers.size();
        fields.forEach(field -> headers.add(columns.header(field)));

        ByteArrayOutputStream content = new ByteArrayOutputStream();
        try (Workbook workbook = new Workbook(content, "cmdb", "1.0")) {
            Worksheet sheet = workbook.newWorksheet(sheetName(ciClass.name()));
            for (int column = 0; column < headers.size(); column++) {
                sheet.value(0, column, headers.get(column));
                sheet.style(0, column).bold().set();
                sheet.width(column, COLUMN_WIDTH);
            }
            sheet.freezePane(0, 1);
            for (int i = 0; i < objects.size(); i++) {
                if (i % PAGE_SIZE == 0) {
                    labels.prepare(objects.subList(i, Math.min(i + PAGE_SIZE, objects.size())));
                }
                ObjectView object = objects.get(i);
                int row = i + 1;
                sheet.value(row, 0, object.id());
                sheet.value(row, 1, object.version());
                if (family) {
                    sheet.value(row, 2, object.className());
                }
                for (int j = 0; j < fields.size(); j++) {
                    ClassField field = fields.get(j);
                    writeCell(sheet, row, offset + j, field,
                            values.toText(field, object.values().get(field.code())));
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Export(ciClass.name() + ".xlsx", content.toByteArray());
    }

    /** 숫자와 날짜는 엑셀에서 계산하고 정렬할 수 있는 형식으로 적는다. 글은 수식으로 해석되지 않는다. */
    private static void writeCell(Worksheet sheet, int row, int column, ClassField field, String text) {
        if (text.isEmpty()) {
            return;
        }
        DataType type = field.multiple() ? DataType.TEXT : field.dataType();
        switch (type) {
            case NUMBER -> sheet.value(row, column, new BigDecimal(text));
            case DATE -> {
                LocalDate date = LocalDate.parse(text);
                if (isExcelDate(date)) {
                    sheet.value(row, column, date);
                    sheet.style(row, column).format("yyyy-mm-dd").set();
                } else {
                    sheet.value(row, column, text);
                }
            }
            case DATETIME -> {
                LocalDateTime time = LocalDateTime.parse(text, ExcelValues.DATE_TIME);
                if (isExcelDate(time.toLocalDate())) {
                    sheet.value(row, column, time);
                    sheet.style(row, column).format("yyyy-mm-dd hh:mm:ss").set();
                } else {
                    sheet.value(row, column, text);
                }
            }
            default -> {
                sheet.value(row, column, text);
                if (text.indexOf('\n') >= 0) {
                    sheet.style(row, column).wrapText(true).set();
                }
            }
        }
    }

    /** 엑셀은 1900년 3월보다 앞선 날짜를 정확히 저장하지 못한다. */
    private static boolean isExcelDate(LocalDate date) {
        return date.isAfter(LocalDate.of(1900, 3, 1));
    }

    private static String sheetName(String name) {
        String safe = name.replaceAll("[\\[\\]:*?/\\\\']", " ").strip();
        return safe.isEmpty() ? "Sheet1" : safe.substring(0, Math.min(safe.length(), MAX_SHEET_NAME));
    }
}
