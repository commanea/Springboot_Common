package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.common.error.Problems;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

/** 웹 보안 설정. */
@Configuration(proxyBeanMethods = false)
class SecurityConfiguration {

    /**
     * 요청의 인증과 보안 헤더를 정한다.
     *
     * <p>API는 {@code Authorization} 헤더로 인증하므로 CSRF 공격이 되지 않는다. 쿠키를 쓰는 세션 연장과 로그아웃은
     * {@code SameSite=Strict}와 전용 헤더로 막는다.
     *
     * @param http       설정 도구
     * @param converter  토큰을 사용자로 바꾸는 변환기
     * @param jsonMapper 오류 본문을 만드는 변환기
     * @return 보안 필터
     */
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, CurrentUserAuthenticationConverter converter,
            AccountRules accountRules,
            JsonMapper jsonMapper) {
        return http
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .cors(cors -> { })
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp
                                .policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.NO_REFERRER)))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/v1/auth/**", "/actuator/health", "/error").permitAll()
                        .requestMatchers("/api/v1/me", "/api/v1/me/password", "/api/v1/me/two-factor/**")
                        .access((authentication, context) -> new AuthorizationDecision(
                                isAddressAllowed(accountRules, authentication.get(), context.getRequest())))
                        .anyRequest().access((authentication, context) -> new AuthorizationDecision(
                                isAddressAllowed(accountRules, authentication.get(), context.getRequest())
                                        && canUseFeatures(authentication.get()))))
                .oauth2ResourceServer(server -> server
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(converter))
                        .authenticationEntryPoint((request, response, e) ->
                                write(response, jsonMapper, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((request, response, e) ->
                                write(response, jsonMapper, blockedReason(accountRules, request))))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, e) ->
                                write(response, jsonMapper, ErrorCode.UNAUTHENTICATED))
                        .accessDeniedHandler((request, response, e) ->
                                write(response, jsonMapper, blockedReason(accountRules, request))))
                .build();
    }

    /**
     * 다른 주소에서 띄운 화면을 허용한다. 설정이 없으면 같은 주소만 쓸 수 있다.
     *
     * @param properties 로그인 설정
     * @return CORS 설정
     */
    @Bean
    CorsConfigurationSource corsConfigurationSource(SecurityProperties properties) {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(properties.allowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        configuration.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE,
                AuthController.REQUESTED_WITH));
        configuration.setExposedHeaders(List.of(HttpHeaders.CONTENT_DISPOSITION));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }

    /**
     * 비밀번호 해시 방식을 정한다. 해시에 방식의 이름이 붙어 나중에 바꿀 수 있다.
     *
     * @return BCrypt를 쓰는 인코더
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    private static boolean canUseFeatures(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof CurrentUser user
                && !user.mustChangePassword() && !user.mustSetUpTwoFactor();
    }

    private static boolean isAddressAllowed(AccountRules rules, Authentication authentication,
            HttpServletRequest request) {
        return authentication != null && authentication.getPrincipal() instanceof CurrentUser user
                && rules.isAddressAllowed(user.permissions(), request.getRemoteAddr());
    }

    /** 기능을 막은 이유. 비밀번호를 먼저 바꾸게 한다. */
    private static ErrorCode blockedReason(AccountRules rules, HttpServletRequest request) {
        if (!(request.getUserPrincipal() instanceof Authentication authentication
                && authentication.getPrincipal() instanceof CurrentUser user)) {
            return ErrorCode.UNAUTHENTICATED;
        }
        if (!rules.isAddressAllowed(user.permissions(), request.getRemoteAddr())) {
            return ErrorCode.ADDRESS_NOT_ALLOWED;
        }
        return user.mustChangePassword() ? ErrorCode.PASSWORD_CHANGE_REQUIRED : ErrorCode.TWO_FACTOR_SETUP_REQUIRED;
    }

    private static void write(HttpServletResponse response, JsonMapper jsonMapper, ErrorCode code)
            throws IOException {
        response.setStatus(code.status().value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), Problems.of(code, code.message(), List.of()));
    }
}
