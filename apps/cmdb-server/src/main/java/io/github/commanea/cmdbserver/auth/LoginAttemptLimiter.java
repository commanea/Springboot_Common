package io.github.commanea.cmdbserver.auth;

/** 접속 주소나 사용자별로 비밀번호 실패를 제한한다. 서버가 여러 대이면 Redis 등으로 구현한 빈으로 바꾼다. */
public interface LoginAttemptLimiter {

    /**
     * 더 시도할 수 있는지 확인한다.
     *
     * @param key 접속 주소처럼 시도한 쪽을 구분하는 값
     * @return 시도할 수 있으면 {@code true}
     */
    boolean isAllowed(String key);

    /**
     * 실패를 기록한다.
     *
     * @param key 접속 주소처럼 시도한 쪽을 구분하는 값
     */
    void recordFailure(String key);
}
