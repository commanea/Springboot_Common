package io.github.commanea.cmdbserver.object;

import java.time.Instant;
import tools.jackson.databind.JsonNode;

/**
 * 변경 이력의 응답 형식.
 *
 * @param id            ID
 * @param action        한 일
 * @param version       그때의 수정 횟수
 * @param changedAt     시각
 * @param changedByName 바꾼 사람
 * @param values        그때의 모든 값
 */
public record ObjectHistory(String id, ChangeType action, int version, Instant changedAt, String changedByName,
        JsonNode values) {
}
