package io.github.commanea.cmdbserver.audit;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 감사 기록의 설정.
 *
 * @param retentionDays 보관할 날의 수. 0이면 지우지 않는다. 실수로 최근 기록을 지우지 않도록 365보다 작을 수 없다
 */
@ConfigurationProperties("cmdb.audit")
record AuditProperties(int retentionDays) {

    private static final int MIN_DAYS = 365;

    AuditProperties {
        if (retentionDays != 0 && retentionDays < MIN_DAYS) {
            throw new IllegalArgumentException("CMDB_AUDIT_RETENTION_DAYS는 0이거나 365 이상이어야 합니다.");
        }
    }
}
