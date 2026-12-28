package io.github.commanea.girorelayagent.sender;

import io.github.commanea.girorelayagent.relay.RelaySender;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * HTTP 송신을 골랐을 때만 필요한 빈과 설정을 등록한다.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "relay.sender", havingValue = "http")
@EnableConfigurationProperties(HttpRelayProperties.class)
class HttpRelayConfiguration {

    /**
     * HTTP 송신기를 만든다. 제한 시간은 {@code spring.http.clients} 설정을 따른다.
     *
     * @param builder    스프링부트가 설정한 HTTP 클라이언트 빌더
     * @param properties HTTP 송신 설정
     * @return HTTP 송신기
     */
    @Bean
    RelaySender httpRelaySender(RestClient.Builder builder, HttpRelayProperties properties) {
        return new HttpRelaySender(builder.build(), properties);
    }
}
