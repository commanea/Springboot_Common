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
 * @param initialAdminPassword 첫 관리자의 비밀번호
 */
@Validated
@ConfigurationProperties("cmdb.security")
public record SecurityProperties(String jwtSecret, @NotNull Duration accessTokenTtl, @NotNull Duration refreshIdleTtl,
        @NotNull Duration sessionMaxTtl, boolean cookieSecure, @DefaultValue List<String> allowedOrigins,
        @Min(1) int maxLoginFailures, @NotNull Duration lockDuration, String initialAdminPassword) {
}
