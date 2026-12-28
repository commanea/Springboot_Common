package io.github.commanea.girorelayagent.relay;

/**
 * 송신 결과.
 *
 * @param status           처리 상태
 * @param externalResponse 외부 시스템의 응답 본문. 없으면 {@code null}
 */
public record RelayResult(Status status, String externalResponse) {

    /** 송신 처리 상태. */
    public enum Status {

        /** 외부 시스템이 정상으로 응답했다. */
        DELIVERED,

        /** 모의 송신이라 외부로 보내지 않았다. */
        SIMULATED
    }
}
