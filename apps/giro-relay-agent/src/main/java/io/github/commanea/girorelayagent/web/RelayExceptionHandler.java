package io.github.commanea.girorelayagent.web;

import io.github.commanea.girorelayagent.relay.RelayException;
import java.util.List;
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
        e.getBody().setProperty("invalidFields", fields);
        return super.handleMethodArgumentNotValid(e, headers, status, request);
    }
}
