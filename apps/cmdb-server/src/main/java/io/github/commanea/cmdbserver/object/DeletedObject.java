package io.github.commanea.cmdbserver.object;

import java.time.Instant;

/**
 * 삭제한 객체.
 *
 * @param id            ID
 * @param classCode     클래스 코드
 * @param name          삭제할 때의 이름
 * @param deletedAt     삭제한 시각
 * @param deletedByName 삭제한 사람
 */
public record DeletedObject(String id, String classCode, String name, Instant deletedAt, String deletedByName) {
}
