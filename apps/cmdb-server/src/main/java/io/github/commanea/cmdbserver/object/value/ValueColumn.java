package io.github.commanea.cmdbserver.object.value;

/** 값을 저장하는 열. 검색과 정렬에서 어느 열을 쓸지 정한다. */
public enum ValueColumn {
    /** 한 줄 텍스트. */
    TEXT,
    /** 여러 줄 텍스트. */
    LONG,
    /** 숫자. */
    NUMBER,
    /** 일시. */
    TIME,
    /** 다른 객체. */
    REFERENCE,
    /** 파일. */
    FILE
}
