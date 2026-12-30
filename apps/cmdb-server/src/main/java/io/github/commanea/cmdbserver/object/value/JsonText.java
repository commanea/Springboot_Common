package io.github.commanea.cmdbserver.object.value;

import tools.jackson.databind.JsonNode;

/** 요청의 JSON 값에서 글자를 꺼낸다. */
final class JsonText {

    private JsonText() {
    }

    /**
     * 문자열을 꺼낸다.
     *
     * @param node JSON 값
     * @return 문자열
     */
    static String require(JsonNode node) {
        if (!node.isString()) {
            throw new InvalidValueException("값의 형식이 맞지 않습니다.");
        }
        return node.stringValue();
    }

    /**
     * 글의 길이와 문자를 검사한다.
     *
     * @param text      글
     * @param maxLength 최대 글자 수
     */
    static void check(String text, int maxLength) {
        if (text.length() > maxLength) {
            throw new InvalidValueException(maxLength + "자까지 입력할 수 있습니다.");
        }
        if (text.indexOf('\0') >= 0) {
            throw new InvalidValueException("사용할 수 없는 문자가 있습니다.");
        }
    }
}
