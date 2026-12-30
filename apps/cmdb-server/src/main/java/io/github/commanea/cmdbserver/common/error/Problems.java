package io.github.commanea.cmdbserver.common.error;

import java.util.List;
import org.springframework.http.ProblemDetail;

/** {@link ErrorCode}를 RFC 9457 응답 본문으로 바꾼다. */
public final class Problems {

    private Problems() {
    }

    /**
     * 응답 본문을 만든다.
     *
     * @param code    오류 종류
     * @param message 사용자에게 보여 줄 문구
     * @param errors  항목별 오류
     * @return 응답 본문
     */
    public static ProblemDetail of(ErrorCode code, String message, List<FieldError> errors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(code.status(), message);
        problem.setProperty("code", code.name());
        problem.setProperty("errors", errors);
        return problem;
    }
}
