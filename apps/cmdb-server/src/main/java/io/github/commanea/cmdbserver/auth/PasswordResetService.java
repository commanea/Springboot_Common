package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.auth.OneTimeTokens.Purpose;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.mail.MailService;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 비밀번호를 잊은 사용자가 메일의 링크로 새 비밀번호를 정하게 한다. */
@Service
public class PasswordResetService {

    private static final Duration LINK_TTL = Duration.ofMinutes(30);
    private static final Duration MIN_INTERVAL = Duration.ofMinutes(1);

    private final AccountMapper accountMapper;
    private final AccountRules accountRules;
    private final Clock clock;
    private final OneTimeTokens tokens;
    private final PasswordService passwordService;
    private final LoginAttemptLimiter attemptLimiter;
    private final MailService mailService;
    private final TaskExecutor taskExecutor;

    PasswordResetService(AccountMapper accountMapper, AccountRules accountRules, Clock clock,
            OneTimeTokens tokens, PasswordService passwordService,
            LoginAttemptLimiter attemptLimiter, MailService mailService,
            @Qualifier("applicationTaskExecutor") TaskExecutor taskExecutor) {
        this.accountMapper = accountMapper;
        this.accountRules = accountRules;
        this.clock = clock;
        this.tokens = tokens;
        this.passwordService = passwordService;
        this.attemptLimiter = attemptLimiter;
        this.mailService = mailService;
        this.taskExecutor = taskExecutor;
    }

    /**
     * 재설정 링크를 보낸다. 계정이 있는지 알 수 없도록 결과를 기다리지 않고 언제나 똑같이 끝난다.
     *
     * @param loginId  로그인 ID
     * @param clientIp 접속 주소
     */
    public void request(String loginId, String clientIp) {
        if (!mailService.isAvailable()) {
            throw ApiException.notFound();
        }
        String attemptKey = "password-reset:" + clientIp;
        if (!attemptLimiter.isAllowed(attemptKey)) {
            throw new ApiException(ErrorCode.TOO_MANY_REQUESTS);
        }
        attemptLimiter.recordFailure(attemptKey);
        taskExecutor.execute(() -> sendLink(loginId));
    }

    private void sendLink(String loginId) {
        accountMapper.findUserIdByLoginHash(Account.loginHash(loginId)).flatMap(accountMapper::findAccount)
                .filter(account -> canReset(account))
                .filter(account -> !tokens.issuedWithin(account.userId(), Purpose.PASSWORD_RESET, MIN_INTERVAL))
                .ifPresent(account -> accountMapper.findEmail(account.userId())
                        .ifPresent(email -> sendLink(account, email)));
    }

    private void sendLink(Account account, String email) {
        tokens.revoke(account.userId(), Purpose.PASSWORD_RESET);
        String token = tokens.issue(account.userId(), Purpose.PASSWORD_RESET, LINK_TTL);
        mailService.send(email, "비밀번호 재설정", """
                %s님, 아래 주소에서 새 비밀번호를 정해 주세요. 30분 동안 한 번만 쓸 수 있습니다.

                %s

                요청하지 않았다면 이 메일을 무시해 주세요. 비밀번호는 바뀌지 않습니다.
                """.formatted(account.name(), mailService.link("/password-reset#token=" + token)));
    }

    /**
     * 링크의 토큰으로 비밀번호를 바꾼다.
     *
     * @param token       링크의 토큰
     * @param newPassword 새 비밀번호
     */
    @Transactional
    public void confirm(String token, String newPassword) {
        String userId = tokens.findUserId(token, Purpose.PASSWORD_RESET)
                .filter(id -> accountMapper.findAccount(id).filter(account -> canReset(account))
                        .isPresent())
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_REQUEST,
                        "시간이 지났거나 이미 쓴 주소입니다. 다시 요청해 주세요."));
        passwordService.replace(userId, newPassword);
    }

    /** 잠긴 계정은 풀 수 있지만, 중지하거나 오래 쓰지 않은 계정은 관리자만 다시 열 수 있다. */
    private boolean canReset(Account account) {
        return Boolean.TRUE.equals(account.enabled()) && account.passwordHash() != null
                && !accountRules.isDormant(account, clock.instant());
    }
}
