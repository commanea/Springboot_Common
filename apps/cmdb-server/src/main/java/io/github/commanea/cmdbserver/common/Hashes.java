package io.github.commanea.cmdbserver.common;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** SHA-256 계산. 비밀번호에는 쓰지 않는다. */
public final class Hashes {

    private Hashes() {
    }

    /**
     * 문자열의 해시를 구한다.
     *
     * @param text 문자열
     * @return 64자의 16진수
     */
    public static String sha256(String text) {
        return HexFormat.of().formatHex(newDigest().digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    /**
     * SHA-256 계산기를 만든다.
     *
     * @return 계산기
     */
    public static MessageDigest newDigest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
