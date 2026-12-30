package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.error.ApiException;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 관리자가 다른 사용자의 계정을 관리한다. */
@Service
public class UserAccountService {

    private final PasswordService passwordService;
    private final TwoFactorService twoFactorService;
    private final GrantMapper grantMapper;
    private final AccountMapper accountMapper;
    private final AccountRules accountRules;
    private final AccessGuard accessGuard;
    private final AuditService auditService;
    private final Clock clock;

    UserAccountService(PasswordService passwordService, TwoFactorService twoFactorService, GrantMapper grantMapper,
            AccountMapper accountMapper, AccountRules accountRules,
            AccessGuard accessGuard, AuditService auditService, Clock clock) {
        this.passwordService = passwordService;
        this.twoFactorService = twoFactorService;
        this.grantMapper = grantMapper;
        this.accountMapper = accountMapper;
        this.accountRules = accountRules;
        this.accessGuard = accessGuard;
        this.auditService = auditService;
        this.clock = clock;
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

    /**
     * 계정의 상태를 조회한다.
     *
     * @param userId 사용자 ID
     * @return 계정의 상태
     */
    @Transactional(readOnly = true)
    public AccountStatus status(String userId) {
        accessGuard.require(Resources.SECURITY, Action.READ);
        Account account = accountMapper.findAccount(userId).orElseThrow(ApiException::notFound);
        Instant lockedUntil = account.lockedUntil();
        return new AccountStatus(account.passwordHash() != null, Boolean.TRUE.equals(account.mustChangePassword()),
                lockedUntil != null && lockedUntil.isAfter(clock.instant()) ? lockedUntil : null,
                account.lastLoginAt(), twoFactorService.isEnabled(userId),
                accountRules.isDormant(account, clock.instant()));
    }

    /**
     * 휴대전화를 잃어버린 사용자의 2단계 인증을 푼다. 자기보다 권한이 많은 사용자는 풀지 못한다.
     *
     * @param userId 사용자 ID
     */
    @Transactional
    public void removeTwoFactor(String userId) {
        accessGuard.require(Resources.SECURITY, Action.UPDATE);
        accountMapper.findAccount(userId).orElseThrow(ApiException::notFound);
        accessGuard.requireCovering(grantMapper.findByUser(userId));
        twoFactorService.remove(userId);
    }

    /**
     * 비밀번호를 여러 번 틀려 잠긴 계정을 푼다.
     *
     * @param userId 사용자 ID
     */
    @Transactional
    public void unlock(String userId) {
        accessGuard.require(Resources.SECURITY, Action.UPDATE);
        accountMapper.findAccount(userId).orElseThrow(ApiException::notFound);
        accessGuard.requireCovering(grantMapper.findByUser(userId));
        accountMapper.unlock(userId);
        auditService.record(AuditEvent.ACCOUNT_UNLOCK, true, "User", userId, null);
    }
}
