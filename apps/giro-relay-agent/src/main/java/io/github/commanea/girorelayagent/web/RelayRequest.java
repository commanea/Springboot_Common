package io.github.commanea.girorelayagent.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.Map;

/**
 * 요청의 {@code data} 파트.
 *
 * @param requestId 클라이언트가 붙인 요청 번호. 로그에 남으므로 영문, 숫자, 하이픈, 밑줄만 받는다
 * @param payload   외부 시스템에 전달할 데이터. 형식은 검사하지 않는다
 */
public record RelayRequest(
        @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,64}") String requestId,
        @NotNull Map<String, Object> payload) {
}
