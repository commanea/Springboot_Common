package io.github.commanea.cmdbserver.common;

/** RFC 4648의 Base32. 사람이 옮겨 적는 값에 쓴다. */
public final class Base32 {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final int BITS = 5;

    private Base32() {
    }

    /**
     * 채움 문자 없이 적는다.
     *
     * @param bytes 값
     * @return 대문자와 숫자로 된 글
     */
    public static String encode(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        int buffer = 0;
        int size = 0;
        for (byte value : bytes) {
            buffer = buffer << Byte.SIZE | value & 0xFF;
            size += Byte.SIZE;
            while (size >= BITS) {
                size -= BITS;
                text.append(ALPHABET.charAt(buffer >> size & 0x1F));
            }
        }
        if (size > 0) {
            text.append(ALPHABET.charAt(buffer << BITS - size & 0x1F));
        }
        return text.toString();
    }
}
