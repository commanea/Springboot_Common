package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;

/** 로그인이나 세션 연장의 실패. 실패 횟수와 감사 기록을 남기기 위해 트랜잭션을 되돌리지 않는다. */
class LoginFailedException extends ApiException {

    LoginFailedException(ErrorCode code) {
        super(code);
    }
}
