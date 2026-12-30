package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.auth.TwoFactorMapper.TwoFactor;
import io.github.commanea.cmdbserver.common.Base32;
import io.github.commanea.cmdbserver.common.Encryptor;
import io.github.commanea.cmdbserver.common.Hashes;
import io.github.commanea.cmdbserver.common.error.ApiException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.OptionalLong;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 2단계 인증을 켜고 끄고 코드를 확인한다. */
@Service
public class TwoFactorService {

    private static final String ISSUER = "CMDB";
    private static final int SECRET_BYTES = 20;
    private static final int MIN_KEY_LENGTH = 32;
    private static final int RECOVERY_CODES = 10;
    private static final int RECOVERY_BYTES = 10;
    private static final String CODE = "code";

    private final TwoFactorMapper mapper;
    private final PasswordService passwordService;
    private final CurrentUserProvider currentUserProvider;
    private final AuditService auditService;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final boolean required;
    /** 암호화 키가 없으면 {@code null}이고 기능을 켤 수 없다. */
    private final Encryptor encryptor;
    private final SecureRandom random = new SecureRandom();

    TwoFactorService(TwoFactorMapper mapper, PasswordService passwordService,
            CurrentUserProvider currentUserProvider, AuditService auditService, ApplicationEventPublisher events,
            Clock clock, SecurityProperties properties) {
        this.mapper = mapper;
        this.passwordService = passwordService;
        this.currentUserProvider = currentUserProvider;
        this.auditService = auditService;
        this.events = events;
        this.clock = clock;
        this.required = properties.twoFactorRequired();
        this.encryptor = encryptor(properties.encryptionKey());
        if (required && encryptor == null) {
            throw new IllegalStateException("CMDB_TWO_FACTOR_REQUIRED를 쓰려면 CMDB_ENCRYPTION_KEY를 지정해 주세요.");
        }
    }

    /**
     * 본인의 설정 상태.
     *
     * @param available         서버에서 쓸 수 있는지 여부
     * @param enabled           켰는지 여부
     * @param required          반드시 켜야 하는지 여부
     * @param recoveryCodesLeft 남은 복구 코드의 수
     */
    public record Status(boolean available, boolean enabled, boolean required, int recoveryCodesLeft) {
    }

    /**
     * 인증 앱에 넣을 값.
     *
     * @param secret 직접 입력할 비밀키
     * @param uri    QR 코드로 만들 주소
     */
    public record Setup(String secret, String uri) {

        /** 로그에 비밀키가 남지 않게 한다. */
        @Override
        public String toString() {
            return "Setup";
        }
    }

    /**
     * 본인의 설정 상태를 조회한다.
     *
     * @return 설정 상태
     */
    @Transactional(readOnly = true)
    public Status status() {
        String userId = currentUserProvider.require().id();
        return new Status(encryptor != null, isEnabled(userId), required, mapper.countRecoveryCodes(userId));
    }

    /**
     * 사용자가 켰는지 확인한다.
     *
     * @param userId 사용자 ID
     * @return 켰으면 {@code true}
     */
    @Transactional(readOnly = true)
    public boolean isEnabled(String userId) {
        return mapper.find(userId).filter(TwoFactor::confirmed).isPresent();
    }

    /**
     * 다른 기능을 쓰기 전에 켜야 하는지 확인한다.
     *
     * @param userId 사용자 ID
     * @return 켜야 하는데 아직 켜지 않았으면 {@code true}
     */
    @Transactional(readOnly = true)
    public boolean mustSetUp(String userId) {
        return required && !isEnabled(userId);
    }

    /**
     * 새 비밀키를 만든다. 코드를 확인하기 전에는 켜지지 않는다.
     *
     * @param password 지금 비밀번호
     * @return 인증 앱에 넣을 값
     */
    @Transactional
    public Setup prepare(String password) {
        CurrentUser user = currentUserProvider.require();
        if (encryptor == null) {
            throw ApiException.conflict("서버에 암호화 키가 없어 켤 수 없습니다. 관리자에게 문의해 주세요.");
        }
        passwordService.requireCurrent(password);
        requireOff(user.id());
        byte[] secret = randomBytes(SECRET_BYTES);
        mapper.delete(user.id());
        mapper.insert(user.id(), encryptor.encrypt(secret, user.id()), clock.instant());
        String text = Base32.encode(secret);
        String label = URLEncoder.encode(ISSUER + ":" + user.loginId(), StandardCharsets.UTF_8).replace("+", "%20");
        return new Setup(text, "otpauth://totp/" + label + "?secret=" + text + "&issuer=" + ISSUER);
    }

    /**
     * 인증 앱의 코드를 확인하고 켠다.
     *
     * @param code 6자리 코드
     * @return 한 번만 보여 줄 복구 코드
     */
    @Transactional
    public List<String> confirm(String code) {
        String userId = currentUserProvider.require().id();
        requireOff(userId);
        TwoFactor pending = mapper.find(userId).orElseThrow(() -> ApiException.conflict("처음부터 다시 설정해 주세요."));
        if (!useTotp(userId, pending, normalize(code))) {
            throw ApiException.invalid(CODE, "코드가 맞지 않습니다. 휴대전화의 시계가 맞는지 확인해 주세요.");
        }
        mapper.confirm(userId);
        mapper.deleteRecoveryCodes(userId);
        List<String> codes = new ArrayList<>();
        for (int i = 0; i < RECOVERY_CODES; i++) {
            String recovery = Base32.encode(randomBytes(RECOVERY_BYTES));
            mapper.insertRecoveryCode(userId, Hashes.sha256(recovery));
            codes.add(String.join("-", recovery.split("(?<=\\G.{4})")));
        }
        auditService.record(AuditEvent.TWO_FACTOR_ENABLE, true, "User", userId, null);
        return codes;
    }

    /**
     * 본인의 2단계 인증을 끈다.
     *
     * @param password 지금 비밀번호
     * @param code     인증 앱의 코드나 복구 코드
     */
    @Transactional
    public void disable(String password, String code) {
        String userId = currentUserProvider.require().id();
        passwordService.requireCurrent(password);
        if (isEnabled(userId) && !verify(userId, code)) {
            passwordService.countFailure(userId);
            throw ApiException.invalid(CODE, "코드가 맞지 않습니다.");
        }
        remove(userId);
    }

    /**
     * 설정과 복구 코드를 지운다. 권한은 부르는 쪽에서 확인한다.
     *
     * @param userId 사용자 ID
     */
    @Transactional
    public void remove(String userId) {
        boolean enabled = isEnabled(userId);
        mapper.delete(userId);
        mapper.deleteRecoveryCodes(userId);
        if (enabled) {
            auditService.record(AuditEvent.TWO_FACTOR_DISABLE, true, "User", userId, null);
            events.publishEvent(new AccountEvent(userId, AccountEvent.Type.TWO_FACTOR_DISABLED));
        }
    }

    /**
     * 켠 사용자의 코드를 확인한다. 맞으면 그 코드는 다시 쓸 수 없다.
     *
     * @param userId 사용자 ID
     * @param code   인증 앱의 코드나 복구 코드
     * @return 맞으면 {@code true}
     */
    @Transactional
    public boolean verify(String userId, String code) {
        String normalized = normalize(code);
        if (normalized.matches("[0-9]{6}")) {
            return mapper.find(userId).filter(TwoFactor::confirmed)
                    .filter(setting -> useTotp(userId, setting, normalized)).isPresent();
        }
        boolean used = mapper.deleteRecoveryCode(userId, Hashes.sha256(normalized)) == 1;
        if (used) {
            events.publishEvent(new AccountEvent(userId, AccountEvent.Type.RECOVERY_CODE_USED));
        }
        return used;
    }

    private boolean useTotp(String userId, TwoFactor setting, String code) {
        if (encryptor == null) {
            return false;
        }
        byte[] secret = encryptor.decrypt(setting.secretCipher(), userId);
        OptionalLong step = Totp.findStep(secret, code, clock.instant());
        return step.isPresent() && mapper.useStep(userId, step.getAsLong()) == 1;
    }

    private void requireOff(String userId) {
        if (isEnabled(userId)) {
            throw ApiException.conflict("이미 켜져 있습니다. 다시 설정하려면 먼저 꺼 주세요.");
        }
    }

    private byte[] randomBytes(int size) {
        byte[] bytes = new byte[size];
        random.nextBytes(bytes);
        return bytes;
    }

    private static String normalize(String code) {
        return code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }

    private static Encryptor encryptor(String key) {
        if (key == null || key.isBlank()) {
            return null;
        }
        if (key.getBytes(StandardCharsets.UTF_8).length < MIN_KEY_LENGTH) {
            throw new IllegalStateException("CMDB_ENCRYPTION_KEY는 32바이트 이상이어야 합니다.");
        }
        return new Encryptor(key);
    }
}
