package io.github.commanea.cmdbserver.auth;

import java.time.Instant;

/**
 * 관리자가 보는 계정의 상태.
 *
 * @param passwordIssued     비밀번호를 발급했는지 여부
 * @param mustChangePassword 임시 비밀번호를 아직 바꾸지 않았는지 여부
 * @param lockedUntil        잠금이 풀리는 시각. 잠기지 않았으면 {@code null}
 * @param lastLoginAt        마지막으로 로그인한 시각
 * @param twoFactorEnabled   2단계 인증을 켰는지 여부
 * @param dormant            오래 로그인하지 않아 멈췄는지 여부
 */
public record AccountStatus(boolean passwordIssued, boolean mustChangePassword, Instant lockedUntil,
        Instant lastLoginAt, boolean twoFactorEnabled, boolean dormant) {
}
