package io.github.commanea.cmdbserver.file;

import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.object.value.FileView;
import java.nio.charset.StandardCharsets;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 파일 API. */
@RestController
@RequestMapping("/api/v1/files")
class FileController {

    private final FileService fileService;
    private final AuditService auditService;

    FileController(FileService fileService, AuditService auditService) {
        this.fileService = fileService;
        this.auditService = auditService;
    }

    /** 파일을 올린다. 받은 ID를 객체의 파일 항목에 넣는다. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    FileView upload(@RequestPart MultipartFile file) {
        StoredFile stored = fileService.upload(file);
        return new FileView(stored.id(), stored.originalName(), stored.contentType(), stored.byteSize());
    }

    /** 브라우저가 내용을 실행하지 않도록 항상 첨부로 보낸다. */
    @GetMapping("/{id}/content")
    ResponseEntity<Resource> download(@PathVariable String id) {
        FileService.Download download = fileService.download(id);
        if (download.file().objectId() != null) {
            auditService.record(AuditEvent.DOWNLOAD, true, "File", download.file().objectId(),
                    download.file().originalName());
        }
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.file().originalName(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.file().contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(download.content());
    }
}
