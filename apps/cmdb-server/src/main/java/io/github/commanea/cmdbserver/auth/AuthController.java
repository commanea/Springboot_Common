package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.auth.AuthenticationService.LoginResult;
import io.github.commanea.cmdbserver.auth.AuthenticationService.Tokens;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.mail.MailService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 로그인 API. 리프레시 토큰은 자바스크립트가 읽지 못하는 쿠키로만 주고받는다. */
@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

    /** 다른 사이트가 폼으로 보낼 수 없는 헤더. 쿠키를 쓰는 요청에 필요하다. */
    static final String REQUESTED_WITH = "X-Requested-With";

    private static final String COOKIE = "cmdb_refresh";

    private final AuthenticationService authenticationService;
    private final PasswordResetService passwordResetService;
    private final MailService mailService;
    private final SecurityProperties properties;
    private final Clock clock;

    AuthController(AuthenticationService authenticationService, PasswordResetService passwordResetService,
            MailService mailService, SecurityProperties properties, Clock clock) {
        this.authenticationService = authenticationService;
        this.passwordResetService = passwordResetService;
        this.mailService = mailService;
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
     * 2단계 인증 요청.
     *
     * @param challenge 로그인 응답으로 받은 확인용 토큰
     * @param code      인증 앱의 코드나 복구 코드
     */
    record TwoFactorRequest(@NotBlank @Size(max = 100) String challenge, @NotBlank @Size(max = 50) String code) {

        /** 로그에 코드가 남지 않게 한다. */
        @Override
        public String toString() {
            return "TwoFactorRequest";
        }
    }

    /**
     * 비밀번호 재설정 메일 요청.
     *
     * @param loginId 로그인 ID
     */
    record ResetRequest(@NotBlank @Size(max = 100) String loginId) {
    }

    /**
     * 메일의 링크로 비밀번호를 바꾸는 요청.
     *
     * @param token       링크의 토큰
     * @param newPassword 새 비밀번호
     */
    record ResetConfirmRequest(@NotBlank @Size(max = 100) String token,
            @NotBlank @Size(max = 200) String newPassword) {

        /** 로그에 비밀번호가 남지 않게 한다. */
        @Override
        public String toString() {
            return "ResetConfirmRequest";
        }
    }

    /**
     * 로그인 화면에서 쓸 수 있는 기능.
     *
     * @param passwordReset 메일로 비밀번호를 재설정할 수 있는지 여부
     */
    record OptionsResponse(boolean passwordReset) {
    }

    /**
     * 로그인 응답.
     *
     * @param accessToken      액세스 토큰. 2단계 인증이 남았으면 {@code null}
     * @param expiresInSeconds 남은 시간(초)
     * @param challenge        2단계 인증이 남았을 때 코드와 함께 보낼 토큰. 끝났으면 {@code null}
     */
    record TokenResponse(String accessToken, long expiresInSeconds, String challenge) {
    }

    /** 로그인 화면에서 쓸 수 있는 기능을 알려 준다. */
    @GetMapping("/options")
    OptionsResponse options() {
        return new OptionsResponse(mailService.isAvailable());
    }

    /** 로그인한다. 2단계 인증을 켠 사용자에게는 {@code accessToken} 대신 {@code challenge}를 준다. */
    @PostMapping("/login")
    ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http,
            @RequestHeader(name = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        LoginResult result = authenticationService.login(request.loginId(), request.password(), http.getRemoteAddr(),
                userAgent);
        return result.tokens() == null ? ResponseEntity.ok(new TokenResponse(null, 0, result.challenge()))
                : respond(result.tokens());
    }

    /** 2단계 인증의 코드로 로그인을 마친다. */
    @PostMapping("/two-factor")
    ResponseEntity<TokenResponse> completeLogin(@Valid @RequestBody TwoFactorRequest request, HttpServletRequest http,
            @RequestHeader(name = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return respond(authenticationService.completeLogin(request.challenge(), request.code(), http.getRemoteAddr(),
                userAgent));
    }

    /** 비밀번호 재설정 메일을 요청한다. 계정이 없어도 똑같이 답한다. */
    @PostMapping("/password-reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void requestReset(@Valid @RequestBody ResetRequest request, HttpServletRequest http) {
        passwordResetService.request(request.loginId(), http.getRemoteAddr());
    }

    /** 메일로 받은 링크의 토큰으로 비밀번호를 바꾼다. */
    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void confirmReset(@Valid @RequestBody ResetConfirmRequest request) {
        passwordResetService.confirm(request.token(), request.newPassword());
    }

    /** 쿠키의 리프레시 토큰으로 액세스 토큰을 다시 받는다. {@code X-Requested-With} 헤더가 필요하다. */
    @PostMapping("/refresh")
    ResponseEntity<TokenResponse> refresh(@CookieValue(name = COOKIE, required = false) String refreshToken,
            @RequestHeader(name = REQUESTED_WITH, required = false) String requestedWith) {
        requireHeader(requestedWith);
        return respond(authenticationService.refresh(refreshToken));
    }

    /** 세션을 끊고 쿠키를 지운다. {@code X-Requested-With} 헤더가 필요하다. */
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
        return response.body(new TokenResponse(tokens.accessToken(), tokens.expiresInSeconds(), null));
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
