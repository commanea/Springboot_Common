package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.AdministratorGuard;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.object.ChangeType;
import io.github.commanea.cmdbserver.object.policy.ObjectChange;
import io.github.commanea.cmdbserver.object.policy.ObjectPolicy;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** 사용자 객체의 규칙. 자기보다 큰 권한을 주거나 관리자가 모두 사라지는 변경을 막는다. */
@Component
class UserPolicy implements ObjectPolicy {

    private static final String ROLES = "roles";
    private static final String ENABLED = "enabled";

    private final GrantMapper grantMapper;
    private final AccessGuard accessGuard;
    private final AdministratorGuard administratorGuard;
    private final CurrentUserProvider currentUserProvider;
    private final LoginSessionMapper sessionMapper;
    private final Clock clock;

    UserPolicy(GrantMapper grantMapper, AccessGuard accessGuard, AdministratorGuard administratorGuard,
            CurrentUserProvider currentUserProvider, LoginSessionMapper sessionMapper, Clock clock) {
        this.grantMapper = grantMapper;
        this.accessGuard = accessGuard;
        this.administratorGuard = administratorGuard;
        this.currentUserProvider = currentUserProvider;
        this.sessionMapper = sessionMapper;
        this.clock = clock;
    }

    @Override
    public boolean supports(ObjectChange change) {
        return change.ciClass().code().equals("User");
    }

    @Override
    public void before(ObjectChange change) {
        administratorGuard.lock();
        if (change.type() != ChangeType.CREATE) {
            accessGuard.requireCovering(grantMapper.findByUser(change.objectId()));
        }
        List<String> addedRoles = new ArrayList<>(ObjectChange.references(change.after(), ROLES));
        addedRoles.removeAll(ObjectChange.references(change.before(), ROLES));
        addedRoles.forEach(roleId -> accessGuard.requireCovering(grantMapper.findByRole(roleId)));
        if (change.objectId().equals(currentUserProvider.require().id()) && !isEnabled(change)) {
            throw ApiException.conflict("자신의 계정은 삭제하거나 중지할 수 없습니다.");
        }
    }

    @Override
    public void after(ObjectChange change) {
        if (change.type() == ChangeType.CREATE) {
            return;
        }
        if (!isEnabled(change)) {
            sessionMapper.revokeByUser(change.objectId(), clock.instant());
        }
        administratorGuard.verify();
    }

    private static boolean isEnabled(ObjectChange change) {
        return "Y".equals(ObjectChange.text(change.after(), ENABLED));
    }
}
