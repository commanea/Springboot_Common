package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.common.Hashes;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 정해진 시간 동안 한 번만 쓰는 토큰. DB에는 해시만 두어 DB가 새어 나가도 쓸 수 없다. */
@Component
class OneTimeTokens {

    private static final int TOKEN_BYTES = 32;

    /** 토큰의 쓰임새. 다른 일에 쓰지 못하게 한다. */
    enum Purpose {
        /** 비밀번호를 확인한 뒤 2단계 인증을 기다리는 로그인. */
        TWO_FACTOR,
        /** 메일로 보낸 비밀번호 재설정 링크. */
        PASSWORD_RESET
    }

    private final OneTimeTokenMapper mapper;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    OneTimeTokens(OneTimeTokenMapper mapper, Clock clock) {
        this.mapper = mapper;
        this.clock = clock;
    }

    /**
     * 토큰을 만든다.
     *
     * @param userId  사용자 ID
     * @param purpose 쓰임새
     * @param ttl     쓸 수 있는 시간
     * @return 사용자에게 줄 토큰
     */
    @Transactional
    String issue(String userId, Purpose purpose, Duration ttl) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant now = clock.instant();
        mapper.insert(Hashes.sha256(token), userId, purpose, now, now.plus(ttl));
        return token;
    }

    /**
     * 토큰의 주인을 찾고 트랜잭션이 끝날 때까지 다른 요청이 쓰지 못하게 한다.
     *
     * @param token   토큰
     * @param purpose 쓰임새
     * @return 사용자 ID. 없거나 시간이 지났으면 비어 있다
     */
    @Transactional
    Optional<String> findUserId(String token, Purpose purpose) {
        return mapper.findUserIdForUpdate(Hashes.sha256(token), purpose, clock.instant());
    }

    /**
     * 최근에 만들었는지 확인한다.
     *
     * @param userId  사용자 ID
     * @param purpose 쓰임새
     * @param within  최근으로 볼 시간
     * @return 만들었으면 {@code true}
     */
    @Transactional(readOnly = true)
    boolean issuedWithin(String userId, Purpose purpose, Duration within) {
        return mapper.countSince(userId, purpose, clock.instant().minus(within)) > 0;
    }

    /**
     * 다 쓴 토큰을 지운다.
     *
     * @param token 토큰
     */
    @Transactional
    void consume(String token) {
        mapper.delete(Hashes.sha256(token));
    }

    /**
     * 사용자의 토큰을 모두 못 쓰게 한다.
     *
     * @param userId  사용자 ID
     * @param purpose 쓰임새
     */
    @Transactional
    void revoke(String userId, Purpose purpose) {
        mapper.deleteByUser(userId, purpose);
    }

    /** 시간이 지난 토큰을 지운다. */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT10M")
    @Transactional
    public void deleteExpired() {
        mapper.deleteExpired(clock.instant());
    }
}
