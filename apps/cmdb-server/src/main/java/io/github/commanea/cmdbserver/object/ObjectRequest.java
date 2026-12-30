package io.github.commanea.cmdbserver.object;

import jakarta.validation.constraints.NotNull;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * 객체의 등록과 수정 요청.
 *
 * @param values  항목 코드별 값. 수정할 때는 보낸 항목만 바꾼다
 * @param version 조회할 때 받은 수정 횟수. 수정할 때만 쓴다
 */
public record ObjectRequest(@NotNull Map<String, JsonNode> values, int version) {
}
