package io.github.commanea.cmdbserver.audit;

import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 보관 기간이 지난 감사 기록을 지운다. */
@Component
public class AuditRetention {

    private static final Logger log = LoggerFactory.getLogger(AuditRetention.class);

    private final AuditMapper auditMapper;
    private final AuditProperties properties;
    private final Clock clock;

    AuditRetention(AuditMapper auditMapper, AuditProperties properties, Clock clock) {
        this.auditMapper = auditMapper;
        this.properties = properties;
        this.clock = clock;
    }

    /** 하루에 한 번 지운다. 기간을 정하지 않았으면 아무것도 하지 않는다. */
    @Scheduled(fixedDelayString = "P1D", initialDelayString = "PT15M")
    @Transactional
    public void deleteExpired() {
        if (properties.retentionDays() == 0) {
            return;
        }
        int deleted = auditMapper.deleteBefore(clock.instant().minus(Duration.ofDays(properties.retentionDays())));
        if (deleted > 0) {
            log.info("보관 기간이 지난 감사 기록 {}건을 지웠습니다.", deleted);
        }
    }
}
