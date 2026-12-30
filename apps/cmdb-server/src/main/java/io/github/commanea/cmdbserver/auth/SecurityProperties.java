package io.github.commanea.cmdbserver.auth;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * 로그인 설정.
 *
 * @param jwtSecret            토큰을 서명하는 비밀키
 * @param accessTokenTtl       액세스 토큰의 수명
 * @param refreshIdleTtl       쓰지 않는 세션이 끝나기까지의 시간
 * @param sessionMaxTtl        로그인한 뒤 세션이 끝나기까지의 시간
 * @param cookieSecure         HTTPS에서만 쿠키를 보낼지 여부
 * @param allowedOrigins       다른 주소의 화면을 허용할 때의 주소
 * @param maxLoginFailures     계정을 잠그는 연속 실패 횟수
 * @param lockDuration         잠그는 시간
 * @param encryptionKey        2단계 인증의 비밀키를 암호화하는 키. 없으면 2단계 인증을 쓸 수 없다
 * @param twoFactorRequired    모든 사용자가 2단계 인증을 켜야 하는지 여부
 * @param passwordMaxDays      비밀번호를 바꿔야 하는 날의 수. 0이면 만료하지 않는다
 * @param dormantDays          로그인하지 않은 계정을 멈추는 날의 수. 0이면 멈추지 않는다
 * @param adminAllowedIps      관리자가 접속할 수 있는 주소나 CIDR 대역. 비어 있으면 제한하지 않는다
 * @param initialAdminPassword 첫 관리자의 비밀번호
 */
@Validated
@ConfigurationProperties("cmdb.security")
public record SecurityProperties(String jwtSecret, @NotNull Duration accessTokenTtl, @NotNull Duration refreshIdleTtl,
        @NotNull Duration sessionMaxTtl, boolean cookieSecure, @DefaultValue List<String> allowedOrigins,
        @Min(1) int maxLoginFailures, @NotNull Duration lockDuration, String encryptionKey,
        boolean twoFactorRequired, @Min(0) int passwordMaxDays, @Min(0) int dormantDays,
        @DefaultValue List<String> adminAllowedIps, String initialAdminPassword) {
}
