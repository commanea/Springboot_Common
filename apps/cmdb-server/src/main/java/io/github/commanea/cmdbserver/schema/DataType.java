package io.github.commanea.cmdbserver.schema;

/** 속성의 자료형. */
public enum DataType {
    /** 한 줄 텍스트. */
    TEXT,
    /** 여러 줄 텍스트. */
    LONG_TEXT,
    /** 서식 있는 텍스트. */
    RICH_TEXT,
    /** 숫자. */
    NUMBER,
    /** 예/아니오. */
    BOOLEAN,
    /** 날짜. */
    DATE,
    /** 일시. */
    DATETIME,
    /** 파일. */
    FILE,
    /** 공통 코드. */
    CODE,
    /** 다른 클래스의 객체. */
    CLASS;

    /**
     * 다른 객체를 가리키는 자료형인지 확인한다.
     *
     * @return 코드나 클래스이면 {@code true}
     */
    public boolean isReference() {
        return this == CODE || this == CLASS;
    }

    /**
     * 중복 금지를 쓸 수 있는지 확인한다.
     *
     * @return 쓸 수 있으면 {@code true}
     */
    public boolean supportsUnique() {
        return this == TEXT || this == NUMBER || this == DATE || this == DATETIME;
    }

    /**
     * 검색어로 찾을 수 있는지 확인한다.
     *
     * @return 찾을 수 있으면 {@code true}
     */
    public boolean supportsSearch() {
        return this == TEXT || this == RICH_TEXT;
    }
}
