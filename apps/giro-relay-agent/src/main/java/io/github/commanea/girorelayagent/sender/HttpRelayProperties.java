package io.github.commanea.girorelayagent.sender;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.nio.charset.Charset;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * HTTP 송신 설정.
 *
 * @param url             외부 시스템의 수신 주소. 저장소에 커밋하지 않고 환경 변수 {@code RELAY_HTTP_URL}로 준다
 * @param responseCharset 외부 시스템이 응답의 문자 집합을 알려 주지 않을 때 쓸 값 (예: {@code EUC-KR})
 */
@Validated
@ConfigurationProperties("relay.http")
record HttpRelayProperties(@NotNull URI url, @DefaultValue("UTF-8") Charset responseCharset) {

    /**
     * 주소를 잘못 적었으면 자료를 보낼 때가 아니라 기동할 때 알 수 있게 한다.
     *
     * @throws IllegalArgumentException 주소가 http나 https로 시작하지 않거나 호스트가 없는 경우
     */
    HttpRelayProperties {
        if (url != null && (url.getHost() == null
                || !("http".equalsIgnoreCase(url.getScheme()) || "https".equalsIgnoreCase(url.getScheme())))) {
            throw new IllegalArgumentException("relay.http.url은 http:// 또는 https://로 시작하는 주소여야 합니다.");
        }
    }
}
