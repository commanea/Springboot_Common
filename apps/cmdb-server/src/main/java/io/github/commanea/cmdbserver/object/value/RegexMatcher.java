package io.github.commanea.cmdbserver.object.value;

import java.util.regex.Pattern;

/** 정규식 검사. 계산이 지나치게 오래 걸리는 정규식이 서버를 멈추게 하지 못하도록 시간을 제한한다. */
final class RegexMatcher {

    private static final long LIMIT_NANOS = 200_000_000L;

    private RegexMatcher() {
    }

    /**
     * 글 전체가 정규식에 맞는지 확인한다.
     *
     * @param pattern 정규식
     * @param text    글
     * @return 맞으면 {@code true}
     * @throws InvalidValueException 제한 시간을 넘긴 경우
     */
    static boolean matches(String pattern, String text) {
        try {
            return Pattern.compile(pattern).matcher(new LimitedText(text, System.nanoTime() + LIMIT_NANOS)).matches();
        } catch (StackOverflowError e) {
            throw new InvalidValueException("속성의 정규식으로 검사할 수 없습니다. 관리자에게 문의해 주세요.");
        }
    }

    /** 정규식 엔진이 글자를 읽을 때마다 제한 시간을 확인하는 글. */
    private record LimitedText(CharSequence text, long deadline) implements CharSequence {

        @Override
        public int length() {
            return text.length();
        }

        @Override
        public char charAt(int index) {
            if (System.nanoTime() - deadline > 0) {
                throw new InvalidValueException("속성의 정규식 검사가 너무 오래 걸립니다. 관리자에게 문의해 주세요.");
            }
            return text.charAt(index);
        }

        @Override
        public CharSequence subSequence(int start, int end) {
            return new LimitedText(text.subSequence(start, end), deadline);
        }

        @Override
        public String toString() {
            return text.toString();
        }
    }
}
