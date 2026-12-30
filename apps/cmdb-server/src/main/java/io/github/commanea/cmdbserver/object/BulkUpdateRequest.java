package io.github.commanea.cmdbserver.object;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * 여러 객체를 한꺼번에 수정하는 요청.
 *
 * @param items 객체별 수정 내용
 */
public record BulkUpdateRequest(@NotEmpty @Size(max = 200) List<@Valid @NotNull Item> items) {

    /**
     * 객체 하나의 수정 내용.
     *
     * @param id      객체 ID
     * @param values  바꿀 항목의 값
     * @param version 조회할 때 받은 수정 횟수
     */
    public record Item(@NotBlank String id, @NotNull Map<String, JsonNode> values, int version) {
    }
}
