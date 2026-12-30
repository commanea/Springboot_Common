package io.github.commanea.girorelayagent.relay;

import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 받은 자료를 외부 시스템으로 중계하고 결과를 기록한다.
 *
 * <p>같은 자료가 두 번 처리되는 것을 막기 위해 자동으로 다시 보내지 않는다.
 */
@Service
public class RelayService {

    private static final Logger log = LoggerFactory.getLogger(RelayService.class);

    private final RelaySender sender;

    /**
     * 송신 방법을 받아 서비스를 만든다.
     *
     * @param sender 송신 방법
     */
    public RelayService(RelaySender sender) {
        this.sender = sender;
    }

    /**
     * 자료를 중계한다. 로그에는 요청 번호와 파일 수만 남기고 데이터와 파일 이름은 남기지 않는다.
     *
     * @param message 중계할 자료
     * @return 송신 결과
     * @throws RelayException 외부 시스템이 정상으로 처리했다고 확인하지 못한 경우
     */
    public RelayResult relay(RelayMessage message) {
        log.info("중계 시작: requestId={}, files={}", message.requestId(), message.files().size());
        long start = System.nanoTime();
        try {
            RelayResult result = sender.send(message);
            log.info("중계 완료: requestId={}, status={}, {}ms",
                    message.requestId(), result.status(), elapsedMillis(start));
            return result;
        } catch (RelayException e) {
            log.warn("중계 실패: requestId={}, reason={}, {}ms",
                    message.requestId(), e.getReason(), elapsedMillis(start), e);
            throw e;
        }
    }

    private static long elapsedMillis(long start) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
    }
}
