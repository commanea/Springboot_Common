package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 조회 기록을 남기기로 한 클래스의 객체를 누가 봤는지 남긴다. */
@Component
class ReadAuditor {

    private final ClassCatalogLoader catalogLoader;
    private final AuditService auditService;

    ReadAuditor(ClassCatalogLoader catalogLoader, AuditService auditService) {
        this.catalogLoader = catalogLoader;
        this.auditService = auditService;
    }

    /**
     * 객체 하나의 조회를 남긴다.
     *
     * @param object 보여 줄 객체
     * @return 같은 객체
     */
    ObjectView viewed(ObjectView object) {
        if (isAudited(catalogLoader.load(), object.classCode())) {
            auditService.record(AuditEvent.VIEW, true, object.classCode(), object.id(), null);
        }
        return object;
    }

    /**
     * 목록의 조회를 클래스별 개수로 남긴다.
     *
     * @param objects 보여 줄 객체
     */
    void listed(List<ObjectView> objects) {
        if (objects.isEmpty()) {
            return;
        }
        ClassCatalog catalog = catalogLoader.load();
        Map<String, Long> counts = objects.stream()
                .collect(Collectors.groupingBy(ObjectView::classCode, Collectors.counting()));
        counts.forEach((classCode, count) -> {
            if (isAudited(catalog, classCode)) {
                auditService.record(AuditEvent.VIEW, true, classCode, null, "목록 " + count + "건");
            }
        });
    }

    private static boolean isAudited(ClassCatalog catalog, String classCode) {
        return catalog.find(classCode).filter(catalog::isReadAudited).isPresent();
    }
}
