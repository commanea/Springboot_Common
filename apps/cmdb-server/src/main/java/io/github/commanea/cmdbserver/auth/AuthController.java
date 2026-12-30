package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.auth.AuthenticationService.Tokens;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 로그인 API. 리프레시 토큰은 자바스크립트가 읽지 못하는 쿠키로만 주고받는다. */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    /** 다른 사이트가 폼으로 보낼 수 없는 헤더. 쿠키를 쓰는 요청에 필요하다. */
    static final String REQUESTED_WITH = "X-Requested-With";

    private static final String COOKIE = "cmdb_refresh";

    private final AuthenticationService authenticationService;
    private final SecurityProperties properties;
    private final Clock clock;

    AuthController(AuthenticationService authenticationService, SecurityProperties properties, Clock clock) {
        this.authenticationService = authenticationService;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * 로그인 요청.
     *
     * @param loginId  로그인 ID
     * @param password 비밀번호
     */
    record LoginRequest(@NotBlank @Size(max = 100) String loginId, @NotBlank @Size(max = 200) String password) {

        /** 로그에 비밀번호가 남지 않게 한다. */
        @Override
        public String toString() {
            return "LoginRequest";
        }
    }

    /**
     * 로그인 응답.
     *
     * @param accessToken      액세스 토큰
     * @param expiresInSeconds 남은 시간(초)
     */
    record TokenResponse(String accessToken, long expiresInSeconds) {
    }

    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http,
            @RequestHeader(name = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return respond(authenticationService.login(request.loginId(), request.password(), http.getRemoteAddr(),
                userAgent));
    }

    @PostMapping("/refresh")
    ResponseEntity<TokenResponse> refresh(@CookieValue(name = COOKIE, required = false) String refreshToken,
            @RequestHeader(name = REQUESTED_WITH, required = false) String requestedWith) {
        requireHeader(requestedWith);
        return respond(authenticationService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    ResponseEntity<Void> logout(@CookieValue(name = COOKIE, required = false) String refreshToken,
            @RequestHeader(name = REQUESTED_WITH, required = false) String requestedWith) {
        requireHeader(requestedWith);
        if (refreshToken != null) {
            authenticationService.logout(refreshToken);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString()).build();
    }

    private ResponseEntity<TokenResponse> respond(Tokens tokens) {
        ResponseEntity.BodyBuilder response = ResponseEntity.ok();
        if (tokens.refreshToken() != null) {
            Duration remaining = Duration.between(clock.instant(), tokens.sessionExpiresAt());
            response.header(HttpHeaders.SET_COOKIE, cookie(tokens.refreshToken(), remaining).toString());
        }
        return response.body(new TokenResponse(tokens.accessToken(), tokens.expiresInSeconds()));
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(COOKIE, value).httpOnly(true).secure(properties.cookieSecure())
                .sameSite("Strict").path("/api/v1/auth").maxAge(maxAge).build();
    }

    private static void requireHeader(String requestedWith) {
        if (requestedWith == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST);
        }
    }
}
