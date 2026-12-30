package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.access.Resources;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자가 다른 사용자의 계정을 관리한다. */
@Service
public class UserAccountService {

    private final PasswordService passwordService;
    private final GrantMapper grantMapper;
    private final AccessGuard accessGuard;

    UserAccountService(PasswordService passwordService, GrantMapper grantMapper, AccessGuard accessGuard) {
        this.passwordService = passwordService;
        this.grantMapper = grantMapper;
        this.accessGuard = accessGuard;
    }

    /**
     * 임시 비밀번호를 발급한다. 자기보다 권한이 많은 사용자에게는 발급하지 못한다.
     *
     * @param userId 사용자 ID
     * @return 한 번만 보여 줄 임시 비밀번호
     */
    @Transactional
    public String resetPassword(String userId) {
        accessGuard.require(Resources.SECURITY, Action.UPDATE);
        accessGuard.requireCovering(grantMapper.findByUser(userId));
        return passwordService.issueTemporary(userId);
    }
}
