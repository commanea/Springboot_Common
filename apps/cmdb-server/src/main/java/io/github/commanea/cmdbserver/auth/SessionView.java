package io.github.commanea.cmdbserver.auth;

import java.time.Instant;

/**
 * 화면에 보여 줄 로그인 세션. 토큰에 관한 정보는 넣지 않는다.
 *
 * @param id         ID
 * @param userId     사용자 ID
 * @param userName   사용자 이름
 * @param createdAt  로그인한 시각
 * @param lastUsedAt 마지막으로 토큰을 바꾼 시각
 * @param expiresAt  계속 써도 끝나는 시각
 * @param clientIp   접속 주소
 * @param userAgent  브라우저 정보
 */
public record SessionView(String id, String userId, String userName, Instant createdAt, Instant lastUsedAt,
        Instant expiresAt, String clientIp, String userAgent) {
}
