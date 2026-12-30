package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.access.PermissionSet;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.Hashes;
import io.github.commanea.cmdbserver.common.Ids;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로그인, 세션 연장, 로그아웃을 처리한다. */
@Service
public class AuthenticationService {

    /** 여러 탭이 같은 토큰을 거의 동시에 쓰는 경우를 봐주는 시간. */
    private static final Duration REUSE_GRACE = Duration.ofSeconds(10);
    /** 비밀번호를 확인한 뒤 코드를 넣을 때까지 기다리는 시간. */
    private static final Duration CHALLENGE_TTL = Duration.ofMinutes(5);
    private static final int TOKEN_BYTES = 32;
    private static final int USER_AGENT_LENGTH = 300;

    private final AccountMapper accountMapper;
    private final LoginSessionMapper sessionMapper;
    private final GrantMapper grantMapper;
    private final JwtTokenService jwtTokenService;
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter attemptLimiter;
    private final AuditService auditService;
    private final TwoFactorService twoFactorService;
    private final OneTimeTokens oneTimeTokens;
    private final ApplicationEventPublisher events;
    private final AccountRules accountRules;
    private final SecurityProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    /** 계정이 없을 때도 같은 시간이 걸리게 하는 해시. */
    private final String dummyHash;

    AuthenticationService(AccountMapper accountMapper, LoginSessionMapper sessionMapper, GrantMapper grantMapper,
            JwtTokenService jwtTokenService, PasswordEncoder passwordEncoder, LoginAttemptLimiter attemptLimiter,
            AuditService auditService, TwoFactorService twoFactorService, OneTimeTokens oneTimeTokens,
            ApplicationEventPublisher events, AccountRules accountRules, SecurityProperties properties, Clock clock) {
        this.accountMapper = accountMapper;
        this.sessionMapper = sessionMapper;
        this.grantMapper = grantMapper;
        this.jwtTokenService = jwtTokenService;
        this.passwordEncoder = passwordEncoder;
        this.attemptLimiter = attemptLimiter;
        this.auditService = auditService;
        this.twoFactorService = twoFactorService;
        this.oneTimeTokens = oneTimeTokens;
        this.events = events;
        this.accountRules = accountRules;
        this.properties = properties;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode(Ids.next());
    }

    /**
     * 로그인 결과.
     *
     * @param accessToken      액세스 토큰
     * @param expiresInSeconds 액세스 토큰의 남은 시간
     * @param refreshToken     새 리프레시 토큰. 바뀌지 않았으면 {@code null}
     * @param sessionExpiresAt 세션이 끝나는 시각
     */
    public record Tokens(String accessToken, long expiresInSeconds, String refreshToken, Instant sessionExpiresAt) {
    }

    /**
     * 비밀번호를 확인한 결과. 둘 중 하나만 있다.
     *
     * @param tokens    토큰. 2단계 인증을 기다리면 {@code null}
     * @param challenge 코드와 함께 보낼 확인용 토큰. 2단계 인증을 켜지 않았으면 {@code null}
     */
    public record LoginResult(Tokens tokens, String challenge) {
    }

    /**
     * 로그인한다. 2단계 인증을 켠 사용자이면 코드를 확인할 때까지 세션을 만들지 않는다.
     *
     * @param loginId   로그인 ID
     * @param password  비밀번호
     * @param clientIp  접속 주소
     * @param userAgent 브라우저 정보
     * @return 토큰이나 확인용 토큰
     */
    @Transactional(noRollbackFor = LoginFailedException.class)
    public LoginResult login(String loginId, String password, String clientIp, String userAgent) {
        if (!attemptLimiter.isAllowed(clientIp)) {
            throw new LoginFailedException(ErrorCode.TOO_MANY_REQUESTS);
        }
        Instant now = clock.instant();
        Account account = accountMapper
                .findUserIdByLoginHash(Account.loginHash(loginId))
                .flatMap(accountMapper::findAccount).orElse(null);
        String hash = account == null || account.passwordHash() == null ? dummyHash : account.passwordHash();
        boolean matched = passwordEncoder.matches(password, hash);
        if (!matched || account == null || !accountRules.isUsable(account, now)) {
            handleFailure(account, now, clientIp, "비밀번호 불일치");
            throw new LoginFailedException(ErrorCode.LOGIN_FAILED);
        }
        if (twoFactorService.isEnabled(account.userId())) {
            return new LoginResult(null,
                    oneTimeTokens.issue(account.userId(), OneTimeTokens.Purpose.TWO_FACTOR, CHALLENGE_TTL));
        }
        return new LoginResult(openSession(account, now, clientIp, userAgent), null);
    }

    /**
     * 2단계 인증의 코드로 로그인을 마친다.
     *
     * @param challenge {@link #login}이 준 확인용 토큰
     * @param code      인증 앱의 코드나 복구 코드
     * @param clientIp  접속 주소
     * @param userAgent 브라우저 정보
     * @return 토큰
     */
    @Transactional(noRollbackFor = LoginFailedException.class)
    public Tokens completeLogin(String challenge, String code, String clientIp, String userAgent) {
        if (!attemptLimiter.isAllowed(clientIp)) {
            throw new LoginFailedException(ErrorCode.TOO_MANY_REQUESTS);
        }
        Instant now = clock.instant();
        Account account = oneTimeTokens.findUserId(challenge, OneTimeTokens.Purpose.TWO_FACTOR)
                .flatMap(accountMapper::findAccount)
                .orElseThrow(() -> new LoginFailedException(ErrorCode.LOGIN_EXPIRED));
        if (!accountRules.isUsable(account, now) || !twoFactorService.verify(account.userId(), code)) {
            handleFailure(account, now, clientIp, "인증 코드 불일치");
            throw new LoginFailedException(ErrorCode.TWO_FACTOR_FAILED);
        }
        oneTimeTokens.consume(challenge);
        return openSession(account, now, clientIp, userAgent);
    }

    private Tokens openSession(Account account, Instant now, String clientIp, String userAgent) {
        PermissionSet permissions = permissionsOf(account.userId());
        if (!accountRules.isAddressAllowed(permissions, clientIp)) {
            auditService.record(AuditEvent.LOGIN, false, account.userId(), account.name(), "User", account.userId(),
                    "허용하지 않은 주소");
            throw new LoginFailedException(ErrorCode.ADDRESS_NOT_ALLOWED);
        }
        accountMapper.recordSuccess(account.userId(), now);
        String secret = newSecret();
        LoginSession session = new LoginSession(Ids.next(), account.userId(), Hashes.sha256(secret), null, now, now,
                now.plus(properties.refreshIdleTtl()), now.plus(properties.sessionMaxTtl()), null, clientIp,
                truncate(userAgent));
        sessionMapper.insert(session);
        auditService.record(AuditEvent.LOGIN, true, account.userId(), account.name(), "User", account.userId(), null);
        return tokens(session, session.id() + "." + secret);
    }

    /**
     * 리프레시 토큰으로 액세스 토큰을 다시 받는다.
     *
     * @param refreshToken 쿠키로 받은 토큰
     * @return 토큰
     */
    @Transactional(noRollbackFor = LoginFailedException.class)
    public Tokens refresh(String refreshToken) {
        String[] parts = split(refreshToken);
        Instant now = clock.instant();
        LoginSession session = sessionMapper.findByIdForUpdate(parts[0]).filter(s -> s.isActive(now))
                .orElseThrow(() -> new LoginFailedException(ErrorCode.UNAUTHENTICATED));
        Account account = accountMapper.findAccount(session.userId())
                .filter(found -> Boolean.TRUE.equals(found.enabled()))
                .orElseThrow(() -> new LoginFailedException(ErrorCode.UNAUTHENTICATED));
        String hash = Hashes.sha256(parts[1]);
        if (sameHash(hash, session.currentHash())) {
            String secret = newSecret();
            sessionMapper.rotate(session.id(), Hashes.sha256(secret), now, now.plus(properties.refreshIdleTtl()));
            return tokens(session, session.id() + "." + secret);
        }
        if (sameHash(hash, session.previousHash())) {
            if (session.rotatedAt().plus(REUSE_GRACE).isAfter(now)) {
                return tokens(session, null);
            }
            // 이미 바뀐 토큰이 다시 왔다. 누군가 훔쳤을 수 있으므로 양쪽 모두 끊는다.
            sessionMapper.revoke(session.id(), now);
            auditService.record(AuditEvent.TOKEN_REUSE, false, account.userId(), account.name(), "Session",
                    session.id(), null);
        }
        throw new LoginFailedException(ErrorCode.UNAUTHENTICATED);
    }

    /**
     * 세션을 끊는다. 이미 끝난 세션이면 아무것도 하지 않는다.
     *
     * @param refreshToken 쿠키로 받은 토큰
     */
    @Transactional(noRollbackFor = LoginFailedException.class)
    public void logout(String refreshToken) {
        String[] parts = split(refreshToken);
        String hash = Hashes.sha256(parts[1]);
        sessionMapper.findByIdForUpdate(parts[0])
                .filter(session -> session.revokedAt() == null)
                .filter(session -> sameHash(hash, session.currentHash()) || sameHash(hash, session.previousHash()))
                .ifPresent(session -> {
                    sessionMapper.revoke(session.id(), clock.instant());
                    String name = accountMapper.findAccount(session.userId()).map(Account::name).orElse(null);
                    auditService.record(AuditEvent.LOGOUT, true, session.userId(), name, "Session", session.id(),
                            null);
                });
    }

    /**
     * 액세스 토큰의 사용자를 지금의 상태로 불러온다.
     *
     * @param userId    사용자 ID
     * @param sessionId 세션 ID
     * @return 사용자. 세션이 끊겼거나 계정이 중지되었으면 비어 있다
     */
    @Transactional(readOnly = true)
    public Optional<CurrentUser> loadCurrentUser(String userId, String sessionId) {
        return sessionMapper.findById(sessionId)
                .filter(session -> session.userId().equals(userId) && session.isActive(clock.instant()))
                .flatMap(session -> accountMapper.findAccount(userId))
                .filter(account -> Boolean.TRUE.equals(account.enabled()) && account.passwordHash() != null)
                .map(account -> new CurrentUser(userId, account.loginId(), account.name(), sessionId,
                        accountRules.mustChangePassword(account, clock.instant()), twoFactorService.mustSetUp(userId),
                        permissionsOf(userId)));
    }

    private PermissionSet permissionsOf(String userId) {
        return new PermissionSet(new HashSet<>(grantMapper.findByUser(userId)));
    }

    /** 끝난 지 30일이 지난 세션을 지운다. */
    @Scheduled(fixedDelayString = "PT6H", initialDelayString = "PT10M")
    @Transactional
    public void deleteExpiredSessions() {
        sessionMapper.deleteExpired(clock.instant().minus(Duration.ofDays(30)));
    }

    /** 없는 계정의 ID는 비밀번호를 잘못 넣은 것일 수 있어 기록하지 않는다. */
    private void handleFailure(Account account, Instant now, String clientIp, String reason) {
        attemptLimiter.recordFailure(clientIp);
        if (account == null) {
            auditService.record(AuditEvent.LOGIN, false, null, null, "User", null, "없는 계정");
            return;
        }
        if (accountRules.isUsable(account, now)) {
            accountMapper.increaseFailure(account.userId());
            if (accountMapper.lockWhenExceeded(account.userId(), properties.maxLoginFailures(),
                    now.plus(properties.lockDuration())) > 0) {
                events.publishEvent(new AccountEvent(account.userId(), AccountEvent.Type.LOCKED));
            }
        }
        auditService.record(AuditEvent.LOGIN, false, account.userId(), account.name(), "User", account.userId(),
                accountRules.isUsable(account, now) ? reason : "잠기거나 중지되거나 오래 쓰지 않은 계정");
    }

    private Tokens tokens(LoginSession session, String refreshToken) {
        return new Tokens(jwtTokenService.issue(session.userId(), session.id()),
                properties.accessTokenTtl().toSeconds(), refreshToken, session.expiresAt());
    }

    private String newSecret() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String[] split(String refreshToken) {
        String[] parts = refreshToken == null ? new String[0] : refreshToken.split("\\.", 2);
        if (parts.length != 2 || parts[0].length() != 36) {
            throw new LoginFailedException(ErrorCode.UNAUTHENTICATED);
        }
        return parts;
    }

    private static boolean sameHash(String hash, String stored) {
        return stored != null && MessageDigest.isEqual(hash.getBytes(), stored.getBytes());
    }

    private static String truncate(String userAgent) {
        return userAgent != null && userAgent.length() > USER_AGENT_LENGTH
                ? userAgent.substring(0, USER_AGENT_LENGTH) : userAgent;
    }
}
