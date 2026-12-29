package io.github.commanea.girorelayagent.sender;

import io.github.commanea.girorelayagent.relay.RelayMessage;
import io.github.commanea.girorelayagent.relay.RelayResult;
import io.github.commanea.girorelayagent.relay.RelaySender;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 외부로 보내지 않는 모의 송신. 외부 시스템 없이 클라이언트를 개발할 때 쓴다.
 */
@Component
@ConditionalOnProperty(name = "relay.sender", havingValue = "stub")
class StubRelaySender implements RelaySender {

    private static final Logger log = LoggerFactory.getLogger(StubRelaySender.class);

    /** 실제로 보내는 것으로 착각하지 않도록 시작할 때 알린다. */
    StubRelaySender() {
        log.warn("모의 송신으로 동작합니다. 받은 자료를 외부로 보내지 않습니다.");
    }

    /**
     * 자료를 보내지 않고 모의 송신이었다는 결과를 돌려준다.
     *
     * @param message 받은 자료
     * @return 상태가 {@link RelayResult.Status#SIMULATED}인 결과
     */
    @Override
    public RelayResult send(RelayMessage message) {
        return new RelayResult(RelayResult.Status.SIMULATED, null);
    }
}
