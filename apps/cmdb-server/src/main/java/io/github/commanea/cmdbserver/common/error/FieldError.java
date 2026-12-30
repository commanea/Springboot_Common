package io.github.commanea.cmdbserver.common.error;

/**
 * 항목 하나의 오류.
 *
 * @param field   항목 코드
 * @param message 사용자에게 보여 줄 문구
 */
public record FieldError(String field, String message) {
}
