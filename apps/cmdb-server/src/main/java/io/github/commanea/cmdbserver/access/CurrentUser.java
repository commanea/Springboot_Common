package io.github.commanea.cmdbserver.access;

/**
 * 요청을 보낸 사용자.
 *
 * @param id                 사용자 객체의 ID. 시스템이 직접 하는 작업이면 {@code null}
 * @param loginId            로그인 ID
 * @param name               이름
 * @param sessionId          로그인 세션 ID
 * @param mustChangePassword 비밀번호를 바꿔야 하는지 여부
 * @param mustSetUpTwoFactor 2단계 인증을 켜야 하는지 여부
 * @param permissions        권한
 */
public record CurrentUser(String id, String loginId, String name, String sessionId, boolean mustChangePassword,
        boolean mustSetUpTwoFactor, PermissionSet permissions) {
}
