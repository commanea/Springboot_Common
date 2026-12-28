package io.github.commanea.girorelayagent.relay;

/**
 * 외부 시스템이 자료를 정상으로 처리했다고 확인하지 못했을 때 발생한다.
 */
public class RelayException extends RuntimeException {

    private final Reason reason;

    /**
     * 실패 이유로 예외를 만든다.
     *
     * @param reason  실패 이유
     * @param message 클라이언트에 보여 줄 설명. 접속 정보나 전문 내용을 넣지 않는다
     * @param cause   원인 예외. 없으면 {@code null}
     */
    public RelayException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    /**
     * 실패 이유를 돌려준다.
     *
     * @return 실패 이유
     */
    public Reason getReason() {
        return reason;
    }

    /** 실패 이유. 클라이언트가 다시 보내도 되는지를 기준으로 나눈다. */
    public enum Reason {

        /** 외부 시스템에 연결하지 못했다. 자료가 전달되지 않았으므로 다시 보내도 된다. */
        NOT_CONNECTED,

        /** 외부 시스템이 요청을 거절했다. 같은 내용을 다시 보내도 거절된다. */
        REJECTED,

        /** 보내기 시작했지만 결과를 받지 못했다. 이미 처리되었을 수 있으므로 확인한 뒤에 다시 보내야 한다. */
        RESULT_UNKNOWN
    }
}
