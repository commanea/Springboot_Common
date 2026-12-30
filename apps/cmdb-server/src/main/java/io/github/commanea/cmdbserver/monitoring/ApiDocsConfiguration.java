package io.github.commanea.cmdbserver.monitoring;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** API 문서. {@code CMDB_API_DOCS=true}일 때만 켜진다. */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty("springdoc.api-docs.enabled")
class ApiDocsConfiguration {

    private static final String SCHEME = "bearer";

    /**
     * 문서의 제목과 인증 방법을 정한다.
     *
     * @return 문서의 기본 정보
     */
    @Bean
    OpenAPI openApi() {
        return new OpenAPI().info(new Info().title("CMDB API").version("v1")
                        .description("/api/v1/auth/login에서 받은 accessToken을 Authorize에 넣으면 시험해 볼 수 있습니다."))
                .components(new Components().addSecuritySchemes(SCHEME,
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme(SCHEME).bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList(SCHEME));
    }

    /**
     * 문서 화면은 로그인 없이 열고, 화면에 필요한 스크립트와 스타일만 허용한다.
     *
     * @param http 설정 도구
     * @return 보안 필터
     */
    @Bean
    @Order(2)
    SecurityFilterChain apiDocsSecurityFilterChain(HttpSecurity http) {
        return http.securityMatcher("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html")
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers.contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:;"
                                + " frame-ancestors 'none'")))
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .build();
    }
}
