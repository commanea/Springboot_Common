package io.github.commanea.cmdbserver.access;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 자원 하나에 대한 동작 하나의 허용.
 *
 * @param resource 자원 이름. {@link Resources} 참고
 * @param action   동작
 */
public record Grant(@NotBlank @Size(max = 100) String resource, @NotNull Action action) {
}
