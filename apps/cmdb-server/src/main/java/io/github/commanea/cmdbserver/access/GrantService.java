package io.github.commanea.cmdbserver.access;

import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 역할에 권한을 준다. */
@Service
public class GrantService {

    private final GrantMapper grantMapper;
    private final RoleLookup roleLookup;
    private final ClassCatalogLoader catalogLoader;
    private final AccessGuard accessGuard;
    private final AdministratorGuard administratorGuard;
    private final AuditService auditService;

    GrantService(GrantMapper grantMapper, RoleLookup roleLookup, ClassCatalogLoader catalogLoader,
            AccessGuard accessGuard, AdministratorGuard administratorGuard, AuditService auditService) {
        this.grantMapper = grantMapper;
        this.roleLookup = roleLookup;
        this.catalogLoader = catalogLoader;
        this.accessGuard = accessGuard;
        this.administratorGuard = administratorGuard;
        this.auditService = auditService;
    }

    /**
     * 역할의 권한을 조회한다.
     *
     * @param roleId 역할 ID
     * @return 권한
     */
    @Transactional(readOnly = true)
    public List<Grant> get(String roleId) {
        accessGuard.require(Resources.SECURITY, Action.READ);
        requireRole(roleId);
        return grantMapper.findByRole(roleId);
    }

    /**
     * 역할의 권한을 모두 바꾼다.
     *
     * @param roleId  역할 ID
     * @param request 새 권한
     * @return 저장한 권한
     */
    @Transactional
    public List<Grant> replace(String roleId, List<Grant> request) {
        accessGuard.require(Resources.SECURITY, Action.UPDATE);
        administratorGuard.lock();
        requireRole(roleId);
        List<Grant> current = grantMapper.findByRole(roleId);
        if (new PermissionSet(Set.copyOf(current)).isAdministrator()) {
            throw ApiException.conflict("관리자 역할의 권한은 바꿀 수 없습니다.");
        }
        Set<Grant> grants = new LinkedHashSet<>(request);
        ClassCatalog catalog = catalogLoader.load();
        grants.forEach(grant -> checkGrantable(catalog, grant));
        // 빼는 권한도 확인해야 자기보다 권한이 많은 역할을 망가뜨리지 못한다.
        List<Grant> touched = new ArrayList<>(current);
        touched.addAll(grants);
        accessGuard.requireCovering(touched);
        grantMapper.deleteByRole(roleId);
        grants.forEach(grant -> grantMapper.insert(roleId, grant));
        auditService.record(AuditEvent.GRANT_CHANGE, true, "Role", roleId, describe(catalog, grants));
        return grantMapper.findByRole(roleId);
    }

    private void requireRole(String roleId) {
        if (!roleLookup.isRole(roleId)) {
            throw ApiException.notFound();
        }
    }

    private static void checkGrantable(ClassCatalog catalog, Grant grant) {
        String resource = grant.resource();
        if (Set.of(Resources.SCHEMA, Resources.SECURITY, Resources.BOARD, Resources.ALL_CLASSES).contains(resource)) {
            return;
        }
        if (resource.equals(Resources.AUDIT)) {
            if (grant.action() != Action.READ) {
                throw ApiException.invalid("resource", "감사 기록은 조회만 허용할 수 있습니다.");
            }
            return;
        }
        if (resource.startsWith(Resources.FIELD_PREFIX)) {
            if (grant.action() != Action.READ && grant.action() != Action.UPDATE) {
                throw ApiException.invalid("resource", "제한한 항목에는 조회와 수정만 허용할 수 있습니다.");
            }
            findField(catalog, resource).filter(ClassField::restricted)
                    .orElseThrow(() -> ApiException.invalid("resource", "제한한 항목이 아닙니다."));
            return;
        }
        CiClass ciClass = resource.startsWith(Resources.CLASS_PREFIX)
                ? catalog.find(resource.substring(Resources.CLASS_PREFIX.length())).orElse(null) : null;
        if (ciClass == null) {
            throw ApiException.invalid("resource", "알 수 없는 자원입니다: " + resource);
        }
        if (Resources.dedicated(ciClass.code()).isPresent() && grant.action() != Action.READ) {
            throw ApiException.invalid("resource", ciClass.name() + "에는 조회만 줄 수 있습니다. 변경은 전용 권한으로 줍니다.");
        }
    }

    private static Optional<ClassField> findField(ClassCatalog catalog, String resource) {
        return catalog.all().stream().flatMap(ciClass -> catalog.fields(ciClass).stream())
                .filter(field -> resource.equals(Resources.ofField(field.id()))).findFirst();
    }

    /** 감사 기록에는 항목의 ID 대신 코드를 적는다. */
    private static String describe(ClassCatalog catalog, Set<Grant> grants) {
        return grants.stream().map(grant -> findField(catalog, grant.resource())
                        .map(field -> Resources.FIELD_PREFIX + field.classCode() + "." + field.code())
                        .orElse(grant.resource()) + ":" + grant.action()).sorted().toList().toString();
    }
}
