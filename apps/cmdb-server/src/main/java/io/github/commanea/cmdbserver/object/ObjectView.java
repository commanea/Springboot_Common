package io.github.commanea.cmdbserver.object;

import java.time.Instant;
import java.util.Map;

/**
 * 객체의 응답 형식.
 *
 * @param id            ID
 * @param classCode     클래스 코드
 * @param className     클래스 이름
 * @param name          대표 항목의 값
 * @param version       수정 횟수
 * @param createdAt     등록 시각
 * @param createdById   등록한 사람의 ID. 시스템이 만들었으면 {@code null}
 * @param createdByName 등록한 사람
 * @param updatedAt     마지막 수정 시각
 * @param updatedByName 마지막으로 수정한 사람
 * @param values        항목 코드별 값. 값이 없는 항목은 빠진다. 여러 값은 목록이다
 */
public record ObjectView(String id, String classCode, String className, String name, int version, Instant createdAt,
        String createdById, String createdByName, Instant updatedAt, String updatedByName, Map<String, Object> values) {
}
