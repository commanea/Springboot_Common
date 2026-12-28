package io.github.commanea.girorelayagent.relay;

/**
 * 외부 시스템으로 자료를 보내는 방법.
 *
 * <p>외부 시스템의 통신 방식이 바뀌면 이 인터페이스의 구현만 새로 만든다.
 */
public interface RelaySender {

    /**
     * 자료를 보내고 외부 시스템의 응답을 기다린다.
     *
     * @param message 보낼 자료
     * @return 송신 결과
     * @throws RelayException 외부 시스템이 정상으로 처리했다고 확인하지 못한 경우
     */
    RelayResult send(RelayMessage message);
}
