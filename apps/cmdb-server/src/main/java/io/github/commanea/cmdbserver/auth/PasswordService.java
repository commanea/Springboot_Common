package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.auth.OneTimeTokens.Purpose;
import io.github.commanea.cmdbserver.common.Ids;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 비밀번호를 바꾸고 발급한다. */
@Service
public class PasswordService {

    private static final int MIN_LENGTH = 10;
    /** BCrypt가 처리할 수 있는 길이. */
    private static final int MAX_BYTES = 72;
    private static final int HISTORY_SIZE = 5;
    private static final int TEMPORARY_LENGTH = 16;
    private static final String FIELD = "newPassword";
    /** 헷갈리는 글자를 뺀 글자 모음. 종류마다 하나씩은 넣는다. */
    private static final List<String> TEMPORARY_CHARACTERS =
            List.of("ABCDEFGHJKLMNPQRSTUVWXYZ", "abcdefghijkmnpqrstuvwxyz", "23456789", "!@#%*-_");

    private final AccountMapper accountMapper;
    private final LoginSessionMapper sessionMapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter attemptLimiter;
    private final CurrentUserProvider currentUserProvider;
    private final AuditService auditService;
    private final OneTimeTokens tokens;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    PasswordService(AccountMapper accountMapper, LoginSessionMapper sessionMapper, PasswordEncoder passwordEncoder,
            LoginAttemptLimiter attemptLimiter, CurrentUserProvider currentUserProvider, AuditService auditService,
            OneTimeTokens tokens, ApplicationEventPublisher events, Clock clock) {
        this.accountMapper = accountMapper;
        this.sessionMapper = sessionMapper;
        this.passwordEncoder = passwordEncoder;
        this.attemptLimiter = attemptLimiter;
        this.currentUserProvider = currentUserProvider;
        this.auditService = auditService;
        this.tokens = tokens;
        this.events = events;
        this.clock = clock;
    }

    /**
     * 본인의 비밀번호를 바꾸고 모든 세션을 끊는다. 다시 로그인해야 한다.
     *
     * @param currentPassword 지금 비밀번호
     * @param newPassword     새 비밀번호
     */
    @Transactional
    public void change(String currentPassword, String newPassword) {
        CurrentUser user = currentUserProvider.require();
        Account account = accountMapper.findAccount(user.id()).orElseThrow(ApiException::notFound);
        requireCurrent(account, currentPassword);
        replace(account, newPassword, null);
    }

    /**
     * 중요한 설정을 바꾸기 전에 본인인지 다시 확인한다.
     *
     * @param password 지금 비밀번호
     */
    @Transactional(readOnly = true)
    public void requireCurrent(String password) {
        requireCurrent(accountMapper.findAccount(currentUserProvider.require().id())
                .orElseThrow(ApiException::notFound), password);
    }

    /**
     * 본인 확인의 실패를 센다.
     *
     * @param userId 사용자 ID
     */
    void countFailure(String userId) {
        attemptLimiter.recordFailure(attemptKey(userId));
    }

    private void requireCurrent(Account account, String password) {
        // 훔친 토큰으로 지금 비밀번호를 알아내지 못하게 한다.
        if (!attemptLimiter.isAllowed(attemptKey(account.userId()))) {
            throw new ApiException(ErrorCode.TOO_MANY_REQUESTS);
        }
        if (!passwordEncoder.matches(password, account.passwordHash())) {
            countFailure(account.userId());
            throw ApiException.invalid("currentPassword", "지금 비밀번호가 맞지 않습니다.");
        }
    }

    private static String attemptKey(String userId) {
        return "password-change:" + userId;
    }

    /**
     * 메일로 본인을 확인한 사용자의 비밀번호를 바꾸고 모든 세션을 끊는다.
     *
     * @param userId      사용자 ID
     * @param newPassword 새 비밀번호
     */
    @Transactional
    void replace(String userId, String newPassword) {
        replace(accountMapper.findAccount(userId).orElseThrow(ApiException::notFound), newPassword, "메일로 재설정");
    }

    private void replace(Account account, String newPassword, String detail) {
        checkPolicy(newPassword, account.loginId());
        if (accountMapper.findRecentPasswords(account.userId(), HISTORY_SIZE).stream()
                .anyMatch(hash -> passwordEncoder.matches(newPassword, hash))) {
            throw ApiException.invalid(FIELD, "최근에 쓴 비밀번호 5개는 다시 쓸 수 없습니다.");
        }
        save(account.userId(), newPassword, false);
        auditService.record(AuditEvent.PASSWORD_CHANGE, true, account.userId(), account.name(), "User",
                account.userId(), detail);
    }

    /**
     * 임시 비밀번호를 발급하고 그 사용자의 세션을 모두 끊는다. 권한은 부르는 쪽에서 확인한다.
     *
     * @param userId 사용자 ID
     * @return 한 번만 보여 줄 임시 비밀번호
     */
    @Transactional
    public String issueTemporary(String userId) {
        String password = temporaryPassword();
        issue(userId, password);
        return password;
    }

    /**
     * 정해진 비밀번호를 발급한다. 첫 로그인 때 바꿔야 한다.
     *
     * @param userId   사용자 ID
     * @param password 비밀번호
     */
    @Transactional
    public void issue(String userId, String password) {
        Account account = accountMapper.findAccount(userId).orElseThrow(ApiException::notFound);
        checkPolicy(password, account.loginId());
        save(userId, password, true);
        auditService.record(AuditEvent.PASSWORD_RESET, true, "User", userId, null);
    }

    private void save(String userId, String password, boolean mustChange) {
        String hash = passwordEncoder.encode(password);
        if (accountMapper.updatePassword(userId, hash, mustChange, clock.instant()) == 0) {
            accountMapper.insertCredential(userId, hash, mustChange, clock.instant());
        }
        accountMapper.insertPasswordHistory(Ids.next(), userId, hash, clock.instant());
        sessionMapper.revokeByUser(userId, clock.instant());
        tokens.revoke(userId, Purpose.PASSWORD_RESET);
        tokens.revoke(userId, Purpose.TWO_FACTOR);
        events.publishEvent(new AccountEvent(userId, AccountEvent.Type.PASSWORD_CHANGED));
    }

    private static void checkPolicy(String password, String loginId) {
        long kinds = Stream.of("[A-Z]", "[a-z]", "[0-9]", "[^A-Za-z0-9\\s]")
                .filter(kind -> Pattern.compile(kind).matcher(password).find()).count();
        if (password.length() < MIN_LENGTH || kinds < 3) {
            throw ApiException.invalid(FIELD, "10자 이상으로, 대문자, 소문자, 숫자, 특수문자 중 3종류를 써 주세요.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw ApiException.invalid(FIELD, "비밀번호가 너무 깁니다.");
        }
        if (password.toLowerCase(Locale.ROOT).contains(loginId.toLowerCase(Locale.ROOT))) {
            throw ApiException.invalid(FIELD, "로그인 ID를 넣을 수 없습니다.");
        }
    }

    private String temporaryPassword() {
        StringBuilder password = new StringBuilder();
        for (int i = 0; i < TEMPORARY_LENGTH; i++) {
            String characters = TEMPORARY_CHARACTERS.get(i % TEMPORARY_CHARACTERS.size());
            password.append(characters.charAt(random.nextInt(characters.length())));
        }
        return password.toString();
    }
}
