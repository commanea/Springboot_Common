package io.github.commanea.cmdbserver.common.error;

import org.springframework.http.HttpStatus;

/** API가 돌려주는 오류의 종류. 화면은 이름으로 오류를 구분한다. */
public enum ErrorCode {

    /** 요청 형식이나 값이 틀림. */
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 내용을 확인해 주세요."),
    /** 항목별 검사를 통과하지 못함. */
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력한 값을 확인해 주세요."),
    /** 로그인하지 않았거나 토큰이 만료됨. */
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "로그인이 필요합니다."),
    /** 로그인 실패. 이유를 구분해 알리지 않는다. */
    LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "로그인 ID 또는 비밀번호가 맞지 않거나 사용할 수 없는 계정입니다."),
    /** 2단계 인증의 코드가 틀림. */
    TWO_FACTOR_FAILED(HttpStatus.UNAUTHORIZED, "인증 코드가 맞지 않거나 사용할 수 없는 계정입니다."),
    /** 2단계 인증을 기다리는 시간이 지남. */
    LOGIN_EXPIRED(HttpStatus.UNAUTHORIZED, "시간이 지났습니다. 처음부터 다시 로그인해 주세요."),
    /** 비밀번호를 바꾸기 전에는 쓸 수 없는 기능. */
    PASSWORD_CHANGE_REQUIRED(HttpStatus.FORBIDDEN, "비밀번호를 먼저 바꿔 주세요."),
    /** 2단계 인증을 켜기 전에는 쓸 수 없는 기능. */
    TWO_FACTOR_SETUP_REQUIRED(HttpStatus.FORBIDDEN, "2단계 인증을 먼저 켜 주세요."),
    /** 관리자가 허용하지 않은 주소에서 접속함. */
    ADDRESS_NOT_ALLOWED(HttpStatus.FORBIDDEN, "이 위치에서는 관리자 계정을 쓸 수 없습니다."),
    /** 권한 없음. */
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없습니다."),
    /** 대상 없음. */
    NOT_FOUND(HttpStatus.NOT_FOUND, "대상을 찾을 수 없습니다."),
    /** 다른 데이터와 겹치거나 사용 중임. */
    CONFLICT(HttpStatus.CONFLICT, "다른 데이터와 충돌합니다."),
    /** 조회한 뒤 다른 사람이 먼저 수정함. */
    VERSION_CONFLICT(HttpStatus.CONFLICT, "다른 사용자가 먼저 수정했습니다. 새로 고친 뒤 다시 시도해 주세요."),
    /** 파일 크기 초과. */
    FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "파일은 20MB까지 올릴 수 있습니다."),
    /** 시도 횟수 초과. */
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "시도가 너무 많습니다. 잠시 후 다시 시도해 주세요."),
    /** 예상하지 못한 오류. */
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "처리하지 못했습니다. 관리자에게 문의해 주세요.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    /**
     * HTTP 상태를 돌려준다.
     *
     * @return HTTP 상태
     */
    public HttpStatus status() {
        return status;
    }

    /**
     * 사용자에게 보여 줄 기본 문구를 돌려준다.
     *
     * @return 기본 문구
     */
    public String message() {
        return message;
    }
}
