package io.github.commanea.girorelayagent.relay;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 외부 시스템으로 보낼 자료 한 건.
 *
 * @param requestId 클라이언트가 붙인 요청 번호. 양쪽 기록을 맞추어 볼 때 쓴다
 * @param payload   외부 시스템에 전달할 데이터
 * @param files     함께 보낼 파일. 없으면 빈 목록
 */
public record RelayMessage(String requestId, Map<String, Object> payload, List<RelayFile> files) {

    /**
     * 받은 데이터를 바꿀 수 없는 형태로 복사한다.
     */
    public RelayMessage {
        // Map.copyOf는 null 값을 거부하고 순서를 지키지 않으므로 쓰지 않는다.
        payload = Collections.unmodifiableMap(new LinkedHashMap<>(payload));
        files = List.copyOf(files);
    }
}
