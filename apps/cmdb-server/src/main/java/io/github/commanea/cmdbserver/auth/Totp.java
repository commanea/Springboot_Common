package io.github.commanea.cmdbserver.auth;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.OptionalLong;
import java.util.stream.LongStream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 시간으로 만드는 일회용 코드(RFC 6238). 인증 앱이 공통으로 지원하는 SHA-1, 6자리, 30초를 쓴다. */
final class Totp {

    private static final int STEP_SECONDS = 30;
    private static final int MODULO = 1_000_000;
    /** 서버와 앱의 시계 차이로 받아들이는 앞뒤 구간의 수. */
    private static final int TOLERANCE = 1;

    private Totp() {
    }

    /**
     * 코드가 맞는 시간 구간을 찾는다.
     *
     * @param secret 비밀키
     * @param code   6자리 숫자
     * @param now    지금
     * @return 구간의 번호. 맞지 않으면 비어 있다
     */
    static OptionalLong findStep(byte[] secret, String code, Instant now) {
        long current = now.getEpochSecond() / STEP_SECONDS;
        return LongStream.rangeClosed(current - TOLERANCE, current + TOLERANCE)
                .filter(step -> MessageDigest.isEqual(code(secret, step).getBytes(), code.getBytes())).findFirst();
    }

    /**
     * 구간의 코드를 만든다.
     *
     * @param secret 비밀키
     * @param step   구간의 번호
     * @return 6자리 숫자
     */
    static String code(byte[] secret, long step) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secret, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(Long.BYTES).putLong(step).array());
            int offset = hash[hash.length - 1] & 0xF;
            int number = ByteBuffer.wrap(hash).getInt(offset) & 0x7FFFFFFF;
            return String.format("%06d", number % MODULO);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
