package io.github.commanea.girorelayagent.web;

import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 웹 요청의 공통 설정.
 */
@Configuration(proxyBeanMethods = false)
class WebConfiguration implements WebMvcConfigurer {

    private final Set<String> allowedHosts;

    /**
     * 설정을 받아 만든다.
     *
     * @param allowedHosts 클라이언트가 접속할 때 쓸 수 있는 호스트 이름
     */
    WebConfiguration(@Value("${relay.allowed-hosts}") Set<String> allowedHosts) {
        this.allowedHosts = allowedHosts;
    }

    /**
     * 허용한 호스트 이름으로 온 요청만 처리하게 한다.
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AllowedHostInterceptor(allowedHosts));
    }

    /**
     * 다른 사이트의 웹페이지가 브라우저로 보내는 요청을 거부한다.
     *
     * <p>허용 목록을 비워 등록해야 거부한다. 등록하지 않으면 스프링은 요청을 그대로 처리한다.
     * 윈도우 앱은 {@code Origin} 헤더를 보내지 않으므로 영향을 받지 않는다.
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**").allowedOrigins();
    }
}
