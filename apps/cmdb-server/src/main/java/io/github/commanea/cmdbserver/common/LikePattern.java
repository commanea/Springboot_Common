package io.github.commanea.cmdbserver.common;

import java.util.Locale;

/** {@code LIKE ... ESCAPE '!'}에 넣을 검색어를 만든다. */
public final class LikePattern {

    private LikePattern() {
    }

    /**
     * 대소문자를 가리지 않는 부분 일치 검색어를 만든다.
     *
     * @param keyword 사용자가 입력한 검색어
     * @return 소문자로 바꾸고 와일드카드를 막은 검색어. 비어 있으면 {@code null}
     */
    public static String contains(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.strip().toLowerCase(Locale.ROOT)
                .replace("!", "!!").replace("%", "!%").replace("_", "!_");
        return "%" + escaped + "%";
    }
}
