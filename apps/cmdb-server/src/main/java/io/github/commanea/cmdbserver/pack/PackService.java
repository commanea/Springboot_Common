package io.github.commanea.cmdbserver.pack;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.object.ObjectService;
import io.github.commanea.cmdbserver.schema.AttributeService;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import io.github.commanea.cmdbserver.schema.ClassService;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 자산관리와 아이템관리 같은 기본 구성을 설치한다. */
@Service
public class PackService {

    private final PackLoader packLoader;
    private final AttributeService attributeService;
    private final ClassService classService;
    private final ObjectService objectService;
    private final ClassCatalogLoader catalogLoader;
    private final AccessGuard accessGuard;
    private final AuditService auditService;
    private final JsonMapper jsonMapper;

    PackService(PackLoader packLoader, AttributeService attributeService, ClassService classService,
            ObjectService objectService, ClassCatalogLoader catalogLoader, AccessGuard accessGuard,
            AuditService auditService, JsonMapper jsonMapper) {
        this.packLoader = packLoader;
        this.attributeService = attributeService;
        this.classService = classService;
        this.objectService = objectService;
        this.catalogLoader = catalogLoader;
        this.accessGuard = accessGuard;
        this.auditService = auditService;
        this.jsonMapper = jsonMapper;
    }

    /**
     * 기본 구성과 설치 여부를 조회한다.
     *
     * @return 기본 구성
     */
    @Transactional(readOnly = true)
    public List<PackView> list() {
        accessGuard.require(Resources.SCHEMA, Action.READ);
        Set<String> existing = existingClasses();
        return packLoader.packs().stream().map(pack -> toView(pack, existing)).toList();
    }

    /**
     * 기본 구성을 설치한다. 하나라도 실패하면 모두 되돌린다.
     *
     * @param code 구성의 코드
     * @return 설치한 구성
     */
    @Transactional
    public PackView install(String code) {
        accessGuard.require(Resources.SCHEMA, Action.CREATE);
        PackDefinition pack = packLoader.packs().stream().filter(item -> item.code().equals(code)).findFirst()
                .orElseThrow(ApiException::notFound);
        Set<String> existing = existingClasses();
        if (toView(pack, existing).installed()) {
            throw ApiException.conflict("이미 설치되어 있습니다.");
        }
        new PackInstallation(pack, attributeService, classService, objectService, jsonMapper, existing).run();
        auditService.record(AuditEvent.INSTALL, true, "Pack", code, null);
        return toView(pack, existing);
    }

    private Set<String> existingClasses() {
        return catalogLoader.load().all().stream().map(CiClass::code).collect(Collectors.toSet());
    }

    private static PackView toView(PackDefinition pack, Set<String> existing) {
        return new PackView(pack.code(), pack.name(), pack.description(), pack.icon(),
                pack.classes().stream().map(PackDefinition.PackClass::name).toList(),
                pack.classes().stream().allMatch(item -> existing.contains(item.code())));
    }
}
