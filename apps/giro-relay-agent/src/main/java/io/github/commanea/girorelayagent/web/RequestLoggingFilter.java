package io.github.commanea.girorelayagent.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.event.Level;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청마다 결과와 걸린 시간을 기록한다. 컨트롤러에 닿기 전에 거부된 요청도 남는다.
 *
 * <p>한 요청의 로그를 묶어 볼 수 있도록 추적 번호를 {@link MDC}에 넣는다. 본문은 기록하지 않는다.
 */
@Component
class RequestLoggingFilter extends OncePerRequestFilter {

    /** 추적 번호를 담는 MDC 이름. {@code application.yml}의 로그 형식에서 쓴다. */
    private static final String TRACE_ID = "traceId";

    private static final int TRACE_ID_LENGTH = 8;

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    /**
     * 요청을 처리하고 결과를 기록한다.
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        // 예외가 밖으로 나가면 응답 상태가 아직 정해지지 않았으므로 500으로 기록한다.
        int status = HttpStatus.INTERNAL_SERVER_ERROR.value();
        MDC.put(TRACE_ID, UUID.randomUUID().toString().substring(0, TRACE_ID_LENGTH));
        try {
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            write(request, status, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
            MDC.remove(TRACE_ID);
        }
    }

    private static void write(HttpServletRequest request, int status, long elapsedMillis) {
        log.atLevel(status < HttpStatus.BAD_REQUEST.value() ? Level.INFO : Level.WARN)
                .log("요청 처리: {} {}, status={}, size={}B, {}ms", request.getMethod(), request.getRequestURI(),
                        status, request.getContentLengthLong(), elapsedMillis);
    }
}
