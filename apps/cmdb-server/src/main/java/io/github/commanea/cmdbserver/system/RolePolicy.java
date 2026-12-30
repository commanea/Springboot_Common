package io.github.commanea.cmdbserver.system;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.AdministratorGuard;
import io.github.commanea.cmdbserver.access.Grant;
import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.access.PermissionSet;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.object.ChangeType;
import io.github.commanea.cmdbserver.object.policy.ObjectChange;
import io.github.commanea.cmdbserver.object.policy.ObjectPolicy;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 역할 객체의 규칙. 자기보다 권한이 많은 역할과 관리자 역할을 지킨다. */
@Component
class RolePolicy implements ObjectPolicy {

    private final GrantMapper grantMapper;
    private final AccessGuard accessGuard;
    private final AdministratorGuard administratorGuard;

    RolePolicy(GrantMapper grantMapper, AccessGuard accessGuard, AdministratorGuard administratorGuard) {
        this.grantMapper = grantMapper;
        this.accessGuard = accessGuard;
        this.administratorGuard = administratorGuard;
    }

    @Override
    public boolean supports(ObjectChange change) {
        return change.ciClass().code().equals("Role") && change.type() != ChangeType.CREATE;
    }

    @Override
    public void before(ObjectChange change) {
        administratorGuard.lock();
        List<Grant> grants = grantMapper.findByRole(change.objectId());
        accessGuard.requireCovering(grants);
        if (change.type() == ChangeType.DELETE && new PermissionSet(Set.copyOf(grants)).isAdministrator()) {
            throw ApiException.conflict("관리자 역할은 삭제할 수 없습니다.");
        }
    }
}
