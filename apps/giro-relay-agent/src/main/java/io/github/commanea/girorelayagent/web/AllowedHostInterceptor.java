package io.github.commanea.girorelayagent.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * {@code Host} 헤더가 허용한 이름이 아닌 요청을 거부한다.
 *
 * <p>공격자가 자기 도메인을 이 PC의 주소로 바꿔 놓고 사용자의 브라우저로 요청하는 DNS 리바인딩을 막는다.
 */
class AllowedHostInterceptor implements HandlerInterceptor {

    private final Set<String> allowedHosts;

    /**
     * 허용할 이름을 받아 만든다.
     *
     * @param allowedHosts 포트를 뺀 호스트 이름이나 IP 주소
     */
    AllowedHostInterceptor(Set<String> allowedHosts) {
        this.allowedHosts = Set.copyOf(allowedHosts);
    }

    /**
     * 요청의 호스트 이름을 검사한다.
     *
     * @return 허용한 이름이면 {@code true}
     * @throws ResponseStatusException 허용하지 않은 이름인 경우
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!allowedHosts.contains(request.getServerName())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "허용하지 않은 호스트 이름입니다.");
        }
        return true;
    }
}
