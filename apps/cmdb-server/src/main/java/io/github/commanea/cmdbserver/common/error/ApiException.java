package io.github.commanea.cmdbserver.common.error;

import java.util.List;

/** 클라이언트에 {@link ErrorCode}로 알릴 수 있는 오류. */
public class ApiException extends RuntimeException {

    private final transient List<FieldError> errors;
    private final ErrorCode code;

    /**
     * 기본 문구로 만든다.
     *
     * @param code 오류 종류
     */
    public ApiException(ErrorCode code) {
        this(code, code.message());
    }

    /**
     * 문구를 정해 만든다.
     *
     * @param code    오류 종류
     * @param message 사용자에게 보여 줄 문구
     */
    public ApiException(ErrorCode code, String message) {
        this(code, message, List.of());
    }

    /**
     * 항목별 오류와 함께 만든다.
     *
     * @param code    오류 종류
     * @param message 사용자에게 보여 줄 문구
     * @param errors  항목별 오류
     */
    public ApiException(ErrorCode code, String message, List<FieldError> errors) {
        super(message);
        this.code = code;
        this.errors = List.copyOf(errors);
    }

    /**
     * 대상을 찾지 못한 오류를 만든다.
     *
     * @return 오류
     */
    public static ApiException notFound() {
        return new ApiException(ErrorCode.NOT_FOUND);
    }

    /**
     * 충돌 오류를 만든다.
     *
     * @param message 사용자에게 보여 줄 문구
     * @return 오류
     */
    public static ApiException conflict(String message) {
        return new ApiException(ErrorCode.CONFLICT, message);
    }

    /**
     * 항목별 검사 오류를 만든다.
     *
     * @param errors 항목별 오류
     * @return 오류
     */
    public static ApiException invalid(List<FieldError> errors) {
        return new ApiException(ErrorCode.VALIDATION_FAILED, ErrorCode.VALIDATION_FAILED.message(), errors);
    }

    /**
     * 항목 하나의 검사 오류를 만든다.
     *
     * @param field   항목 코드
     * @param message 문구
     * @return 오류
     */
    public static ApiException invalid(String field, String message) {
        return invalid(List.of(new FieldError(field, message)));
    }

    /**
     * 오류 종류를 돌려준다.
     *
     * @return 오류 종류
     */
    public ErrorCode code() {
        return code;
    }

    /**
     * 항목별 오류를 돌려준다.
     *
     * @return 항목별 오류. 없으면 빈 목록
     */
    public List<FieldError> errors() {
        return errors;
    }
}
