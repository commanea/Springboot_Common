package io.github.commanea.cmdbserver.object;

import java.time.Instant;

/**
 * 객체의 기본 정보.
 *
 * @param id            ID
 * @param classId       클래스 ID
 * @param name          대표 항목의 값
 * @param version       수정 횟수
 * @param createdAt     등록 시각
 * @param createdById   등록한 사람의 ID
 * @param createdByName 등록한 사람
 * @param updatedAt     마지막 수정 시각
 * @param updatedByName 마지막으로 수정한 사람
 */
record ObjectRow(String id, String classId, String name, int version, Instant createdAt, String createdById,
        String createdByName, Instant updatedAt, String updatedByName) {
}
