package io.github.commanea.cmdbserver.excel;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 엑셀 API. */
@RestController
@RequestMapping("/api/v1/classes/{classCode}/excel")
class ExcelController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ExcelExportService exportService;
    private final ExcelImportService importService;

    ExcelController(ExcelExportService exportService, ExcelImportService importService) {
        this.exportService = exportService;
        this.importService = importService;
    }

    /** 값에 쉼표가 있어도 나뉘지 않도록 {@code filter}는 변환하지 않은 파라미터에서 꺼낸다. */
    @GetMapping
    ResponseEntity<byte[]> export(@PathVariable String classCode, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sort, @RequestParam MultiValueMap<String, String> parameters,
            @RequestParam(defaultValue = "UTC") ZoneId zone, @RequestParam(defaultValue = "false") boolean template) {
        ExcelExportService.Export export = template ? exportService.template(classCode)
                : exportService.export(classCode, keyword, parameters.getOrDefault("filter", List.of()), sort, zone);
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(export.name(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString()).body(export.content());
    }

    /** 엑셀 파일로 객체를 등록하고 수정한다. {@code dryRun}이면 검사만 한다. */
    @PostMapping
    ImportResult load(@PathVariable String classCode, @RequestPart MultipartFile file,
            @RequestParam(defaultValue = "false") boolean dryRun, @RequestParam(defaultValue = "UTC") ZoneId zone) {
        return importService.load(classCode, file, dryRun, zone);
    }
}
