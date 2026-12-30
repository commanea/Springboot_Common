package io.github.commanea.cmdbserver.audit;

import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.common.Ids;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** 보안과 관련된 사건을 남긴다. 비밀번호, 토큰, 객체의 값은 넘기지 않는다. */
@Service
public class AuditService {

    private static final int DETAIL_LENGTH = 1000;

    private final AuditMapper auditMapper;
    private final CurrentUserProvider currentUserProvider;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    AuditService(AuditMapper auditMapper, CurrentUserProvider currentUserProvider, MeterRegistry meterRegistry,
            Clock clock) {
        this.auditMapper = auditMapper;
        this.currentUserProvider = currentUserProvider;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    /**
     * 로그인한 사용자가 한 일을 남긴다. 진행 중인 트랜잭션이 되돌려지면 함께 사라진다.
     *
     * @param event      사건
     * @param success    성공 여부
     * @param targetType 대상의 종류
     * @param targetId   대상의 ID
     * @param detail     설명
     */
    public void record(AuditEvent event, boolean success, String targetType, String targetId, String detail) {
        CurrentUser user = currentUserProvider.find().orElse(null);
        record(event, success, user == null ? null : user.id(), user == null ? null : user.name(),
                targetType, targetId, detail);
    }

    /**
     * 사용자를 지정해 남긴다. 로그인처럼 아직 인증되지 않은 요청에 쓴다.
     *
     * @param event      사건
     * @param success    성공 여부
     * @param actorId    사용자 ID
     * @param actorName  사용자 이름
     * @param targetType 대상의 종류
     * @param targetId   대상의 ID
     * @param detail     설명
     */
    public void record(AuditEvent event, boolean success, String actorId, String actorName, String targetType,
            String targetId, String detail) {
        String shortDetail = detail != null && detail.length() > DETAIL_LENGTH
                ? detail.substring(0, DETAIL_LENGTH) : detail;
        auditMapper.insert(new AuditEntry(Ids.next(), clock.instant(), event, success, actorId, actorName,
                clientIp(), targetType, targetId, shortDetail));
        meterRegistry.counter("cmdb.audit.events", "event", event.name(), "success", String.valueOf(success))
                .increment();
    }

    private static String clientIp() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes
                ? attributes.getRequest().getRemoteAddr() : null;
    }
}
