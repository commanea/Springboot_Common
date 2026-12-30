package io.github.commanea.cmdbserver.monitoring;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;

/** 지표는 사람의 로그인 대신 수집기에 준 고정 토큰으로 지킨다. */
@Configuration(proxyBeanMethods = false)
class MonitoringSecurityConfiguration {

    /**
     * 지표 주소의 보안을 정한다. 토큰을 지정하지 않으면 아무도 볼 수 없다.
     *
     * @param http  설정 도구
     * @param token 수집기에 준 토큰
     * @return 보안 필터
     */
    @Bean
    @Order(1)
    SecurityFilterChain metricsSecurityFilterChain(HttpSecurity http,
            @Value("${cmdb.monitoring.metrics-token:}") String token) {
        byte[] expected = ("Bearer " + token).getBytes(StandardCharsets.UTF_8);
        return http.securityMatcher("/actuator/prometheus")
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(requests -> requests.anyRequest().access((authentication, context) -> {
                    String header = context.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
                    return new AuthorizationDecision(!token.isBlank() && header != null
                            && MessageDigest.isEqual(expected, header.getBytes(StandardCharsets.UTF_8)));
                }))
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }
}
