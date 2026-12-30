package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.common.Hashes;
import java.time.Instant;
import java.util.Locale;

/**
 * 사용자 객체와 비밀번호 정보를 합친 계정.
 *
 * @param userId             사용자 객체의 ID
 * @param loginId            로그인 ID
 * @param name               이름
 * @param enabled            사용 여부
 * @param passwordHash       비밀번호 해시. 아직 발급하지 않았으면 {@code null}
 * @param mustChangePassword 비밀번호를 바꿔야 하는지 여부
 * @param lockedUntil        잠금이 풀리는 시각
 * @param lastLoginAt        마지막으로 로그인한 시각
 */
record Account(String userId, String loginId, String name, Boolean enabled, String passwordHash,
        Boolean mustChangePassword, Instant lockedUntil, Instant lastLoginAt) {

    /**
     * 로그인 ID로 계정을 찾는 해시를 구한다.
     *
     * @param loginId 입력한 로그인 ID
     * @return 해시
     */
    static String loginHash(String loginId) {
        return Hashes.sha256(loginId.strip().toLowerCase(Locale.ROOT));
    }

    /**
     * 로그인할 수 있는 상태인지 확인한다.
     *
     * @param now 지금
     * @return 사용 중이고 비밀번호가 있으며 잠기지 않았으면 {@code true}
     */
    boolean isUsable(Instant now) {
        return Boolean.TRUE.equals(enabled) && passwordHash != null
                && (lockedUntil == null || !lockedUntil.isAfter(now));
    }
}
