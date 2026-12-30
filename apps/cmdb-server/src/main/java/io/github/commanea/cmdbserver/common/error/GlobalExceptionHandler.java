package io.github.commanea.cmdbserver.common.error;

import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** 모든 API의 오류를 같은 형식으로 바꾼다. 내부 정보는 응답에 넣지 않는다. */
@RestControllerAdvice
class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final AuditService auditService;

    GlobalExceptionHandler(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * 업무 규칙 오류를 응답으로 바꾼다. 권한 거부는 감사 기록에 남긴다.
     *
     * @param e       오류
     * @param request 요청
     * @return 응답
     */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(ApiException e, WebRequest request) {
        if (e.code() == ErrorCode.FORBIDDEN) {
            auditService.record(AuditEvent.ACCESS_DENIED, false, "Request", null, request.getDescription(false));
        }
        return respond(e.code(), e.getMessage(), e.errors());
    }

    /**
     * 동시에 저장해 중복 검사를 지나친 경우를 충돌로 알린다.
     *
     * @param e 오류
     * @return 응답
     */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(DuplicateKeyException e) {
        log.debug("중복 키", e);
        return respond(ErrorCode.CONFLICT, "이미 사용 중인 값입니다.", List.of());
    }

    /**
     * 동시에 삭제하거나 참조해 외래 키를 어긴 경우를 충돌로 알린다.
     *
     * @param e 오류
     * @return 응답
     */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(DataIntegrityViolationException e) {
        log.warn("무결성 제약 위반", e);
        return respond(ErrorCode.CONFLICT, "다른 데이터에서 사용 중이거나 이미 삭제된 대상입니다.", List.of());
    }

    /**
     * 여러 사용자가 같은 데이터를 동시에 바꾸다 DB가 한쪽을 취소한 경우를 충돌로 알린다.
     *
     * @param e 오류
     * @return 응답
     */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(ConcurrencyFailureException e) {
        log.warn("동시 처리 충돌", e);
        return respond(ErrorCode.CONFLICT, "다른 요청과 겹쳐 처리하지 못했습니다. 다시 시도해 주세요.", List.of());
    }

    /**
     * 예상하지 못한 오류를 기록하고 내용 없이 알린다.
     *
     * @param e 오류
     * @return 응답
     */
    @ExceptionHandler
    ResponseEntity<ProblemDetail> handle(Exception e) {
        log.error("처리하지 못한 오류", e);
        return respond(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.message(), List.of());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldError> errors = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(error.getField(), error.getDefaultMessage()))
                .toList();
        ErrorCode code = ErrorCode.VALIDATION_FAILED;
        return ResponseEntity.status(code.status()).body(Problems.of(code, code.message(), errors));
    }

    @Override
    protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException e,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ErrorCode code = ErrorCode.FILE_TOO_LARGE;
        return ResponseEntity.status(code.status()).body(Problems.of(code, code.message(), List.of()));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ErrorCode code = status.value() == 404 ? ErrorCode.NOT_FOUND
                : status.is4xxClientError() ? ErrorCode.INVALID_REQUEST : ErrorCode.INTERNAL_ERROR;
        ProblemDetail problem = Problems.of(code, code.message(), List.of());
        problem.setStatus(status.value());
        return ResponseEntity.status(status).headers(headers).body(problem);
    }

    private static ResponseEntity<ProblemDetail> respond(ErrorCode code, String message, List<FieldError> errors) {
        return ResponseEntity.status(code.status()).body(Problems.of(code, message, errors));
    }
}
