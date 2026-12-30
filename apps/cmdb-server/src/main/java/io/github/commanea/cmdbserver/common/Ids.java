package io.github.commanea.cmdbserver.common;

import java.security.SecureRandom;
import java.util.UUID;

/** DB에 기대지 않고 ID를 만든다. 시간순으로 커지는 UUIDv7이라 색인에 유리하다. */
public final class Ids {

    private static final SecureRandom RANDOM = new SecureRandom();

    private Ids() {
    }

    /**
     * 새 ID를 만든다.
     *
     * @return 36자의 UUIDv7
     */
    public static String next() {
        long high = System.currentTimeMillis() << 16 | 0x7000L | RANDOM.nextInt(0x1000);
        long low = RANDOM.nextLong() & 0x3FFF_FFFF_FFFF_FFFFL | 0x8000_0000_0000_0000L;
        return new UUID(high, low).toString();
    }
}
