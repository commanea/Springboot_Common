package io.github.commanea.cmdbserver.excel;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.object.ObjectService;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import java.time.ZoneId;
import java.util.List;
import org.dhatim.fastexcel.reader.Row;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.json.JsonMapper;

/** 엑셀 파일로 객체를 등록하고 수정한다. 화면에서 하나씩 저장할 때와 같은 권한과 규칙을 적용한다. */
@Service
public class ExcelImportService {

    private static final int MAX_ROWS = 2000;

    private final ObjectService objectService;
    private final ClassCatalogLoader catalogLoader;
    private final ReferenceLabelFactory labelFactory;
    private final AccessGuard accessGuard;
    private final AuditService auditService;
    private final TransactionTemplate transactionTemplate;
    private final JsonMapper jsonMapper;

    ExcelImportService(ObjectService objectService, ClassCatalogLoader catalogLoader,
            ReferenceLabelFactory labelFactory, AccessGuard accessGuard, AuditService auditService,
            TransactionTemplate transactionTemplate, JsonMapper jsonMapper) {
        this.objectService = objectService;
        this.catalogLoader = catalogLoader;
        this.labelFactory = labelFactory;
        this.accessGuard = accessGuard;
        this.auditService = auditService;
        this.transactionTemplate = transactionTemplate;
        this.jsonMapper = jsonMapper;
    }

    /**
     * 파일의 행을 모두 저장한다. 검사만 할 때도 실제로 저장해 본 뒤 되돌려, 중복 같은 규칙까지 똑같이 확인한다.
     *
     * @param classCode 클래스 코드
     * @param file      엑셀 파일
     * @param dryRun    검사만 할지 여부
     * @param zone      일시를 읽을 시간대
     * @return 결과
     */
    public ImportResult load(String classCode, MultipartFile file, boolean dryRun, ZoneId zone) {
        // 권한이 없는 사람이 큰 파일로 서버를 바쁘게 하지 못하도록 파일을 열기 전에 확인한다.
        accessGuard.require(catalogLoader.load().require(classCode), Action.READ);
        List<Row> rows = ExcelSheet.read(file, MAX_ROWS + 1);
        if (rows.size() < 2) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "가져올 행이 없습니다.");
        }
        return transactionTemplate.execute(status -> {
            ClassCatalog catalog = catalogLoader.load();
            CiClass ciClass = catalog.require(classCode);
            ReferenceLabels labels = labelFactory.create(catalog);
            ImportResult result = new ExcelImport(objectService, jsonMapper, catalog, ciClass,
                    catalog.fields(ciClass).stream().filter(field -> accessGuard.can(field, Action.READ)).toList(),
                    labels, new ExcelValues(labels, zone)).run(rows);
            if (dryRun || !result.errors().isEmpty()) {
                status.setRollbackOnly();
                return result;
            }
            auditService.record(AuditEvent.IMPORT, true, classCode, null,
                    "등록 " + result.created() + "건, 수정 " + result.updated() + "건");
            return new ImportResult(true, result.created(), result.updated(), result.unchanged(), List.of());
        });
    }
}
