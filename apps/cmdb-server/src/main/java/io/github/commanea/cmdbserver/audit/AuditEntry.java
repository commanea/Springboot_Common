package io.github.commanea.cmdbserver.audit;

import java.time.Instant;

/**
 * 감사 기록 한 건.
 *
 * @param id         ID
 * @param occurredAt 일어난 시각
 * @param eventType  사건
 * @param success    성공 여부
 * @param actorId    사용자 ID
 * @param actorName  그때의 사용자 이름
 * @param clientIp   접속 주소
 * @param targetType 대상의 종류
 * @param targetId   대상의 ID
 * @param detail     설명
 */
public record AuditEntry(String id, Instant occurredAt, AuditEvent eventType, boolean success, String actorId,
        String actorName, String clientIp, String targetType, String targetId, String detail) {
}
