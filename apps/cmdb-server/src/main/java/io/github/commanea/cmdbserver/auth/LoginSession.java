package io.github.commanea.cmdbserver.auth;

import java.time.Instant;

/**
 * 로그인 세션. 리프레시 토큰은 해시만 저장한다.
 *
 * @param id           ID
 * @param userId       사용자 ID
 * @param currentHash  지금 쓸 수 있는 토큰의 해시
 * @param previousHash 바로 전 토큰의 해시
 * @param rotatedAt    마지막으로 토큰을 바꾼 시각
 * @param createdAt    로그인한 시각
 * @param idleUntil    쓰지 않으면 끝나는 시각
 * @param expiresAt    계속 써도 끝나는 시각
 * @param revokedAt    끊긴 시각
 * @param clientIp     접속 주소
 * @param userAgent    브라우저 정보
 */
record LoginSession(String id, String userId, String currentHash, String previousHash, Instant rotatedAt,
        Instant createdAt, Instant idleUntil, Instant expiresAt, Instant revokedAt, String clientIp,
        String userAgent) {

    /**
     * 살아 있는 세션인지 확인한다.
     *
     * @param now 지금
     * @return 끊기거나 만료되지 않았으면 {@code true}
     */
    boolean isActive(Instant now) {
        return revokedAt == null && idleUntil.isAfter(now) && expiresAt.isAfter(now);
    }
}
