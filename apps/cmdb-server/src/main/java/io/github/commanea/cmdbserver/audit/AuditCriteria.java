package io.github.commanea.cmdbserver.audit;

import java.time.Instant;

/**
 * 감사 기록의 검색 조건. {@code null}인 조건은 쓰지 않는다.
 *
 * @param from     이 시각부터
 * @param to       이 시각 전까지
 * @param event    사건
 * @param success  성공 여부
 * @param keyword  사용자 이름과 접속 주소에서 찾을 {@code LIKE} 검색어
 * @param targetId 대상의 ID
 * @param offset   건너뛸 개수
 * @param size     가져올 개수
 */
record AuditCriteria(Instant from, Instant to, AuditEvent event, Boolean success, String keyword, String targetId,
        int offset, int size) {
}
