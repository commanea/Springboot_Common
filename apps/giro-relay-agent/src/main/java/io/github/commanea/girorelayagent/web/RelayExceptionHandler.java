package io.github.commanea.girorelayagent.web;

import io.github.commanea.girorelayagent.relay.RelayException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * 오류를 RFC 9457 형식({@code application/problem+json})의 응답으로 바꾼다.
 */
@RestControllerAdvice
class RelayExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String INVALID_FIELDS = "invalidFields";

    private static final Logger log = LoggerFactory.getLogger(RelayExceptionHandler.class);

    /**
     * 송신 실패를 응답으로 바꾼다. 클라이언트는 {@code reason}으로 다시 보내도 되는지 판단한다.
     *
     * @param e 송신 실패
     * @return 결과를 모르면 504, 나머지는 502
     */
    @ExceptionHandler
    ProblemDetail handleRelayException(RelayException e) {
        HttpStatus status = switch (e.getReason()) {
            case NOT_CONNECTED, REJECTED -> HttpStatus.BAD_GATEWAY;
            case RESULT_UNKNOWN -> HttpStatus.GATEWAY_TIMEOUT;
        };
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, e.getMessage());
        problem.setProperty("reason", e.getReason());
        return problem;
    }

    /**
     * 값이 잘못된 항목의 이름을 {@code invalidFields}에 담는다.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<String> fields = e.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField())
                .distinct()
                .toList();
        e.getBody().setProperty(INVALID_FIELDS, fields);
        return super.handleMethodArgumentNotValid(e, headers, status, request);
    }

    /**
     * 요청을 거부한 이유를 기록한다. 예외 메시지에는 받은 값이 들어 있을 수 있어 응답에 담은 설명만 남긴다.
     */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(e, body, headers, status, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            Object fields = problem.getProperties() == null ? null : problem.getProperties().get(INVALID_FIELDS);
            log.warn("요청 거부: status={}, type={}, detail={}, invalidFields={}",
                    status.value(), e.getClass().getSimpleName(), problem.getDetail(), fields);
        }
        return response;
    }
}
