package io.github.commanea.cmdbserver.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** 서버의 메모리에 실패 횟수를 둔다. 메모리를 모두 쓰지 않도록 오래된 것부터 버린다. */
@Component
class InMemoryLoginAttemptLimiter implements LoginAttemptLimiter {

    private static final int MAX_FAILURES = 30;
    private static final int MAX_KEYS = 10_000;
    private static final Duration WINDOW = Duration.ofMinutes(10);

    private final Clock clock;
    private final Map<String, Failures> failuresByKey = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Failures> eldest) {
            return size() > MAX_KEYS;
        }
    };

    InMemoryLoginAttemptLimiter(Clock clock) {
        this.clock = clock;
    }

    /**
     * 한 쪽의 실패.
     *
     * @param count 횟수
     * @param until 횟수를 다시 세기 시작하는 시각
     */
    private record Failures(int count, Instant until) {
    }

    @Override
    public synchronized boolean isAllowed(String key) {
        Failures failures = failuresByKey.get(key);
        return failures == null || failures.count() < MAX_FAILURES || !failures.until().isAfter(clock.instant());
    }

    @Override
    public synchronized void recordFailure(String key) {
        Instant now = clock.instant();
        Failures failures = failuresByKey.get(key);
        boolean expired = failures == null || !failures.until().isAfter(now);
        failuresByKey.put(key,
                expired ? new Failures(1, now.plus(WINDOW)) : new Failures(failures.count() + 1, failures.until()));
    }
}
