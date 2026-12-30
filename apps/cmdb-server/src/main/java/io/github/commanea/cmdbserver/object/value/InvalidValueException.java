package io.github.commanea.cmdbserver.object.value;

/** 값이 속성의 제약에 맞지 않음. 문구를 항목의 오류로 보여 준다. */
public class InvalidValueException extends RuntimeException {

    /**
     * 만든다.
     *
     * @param message 사용자에게 보여 줄 문구
     */
    public InvalidValueException(String message) {
        super(message, null, false, false);
    }
}
