package io.github.commanea.cmdbserver.access;

/** 자원에 할 수 있는 동작. */
public enum Action {
    /** 조회. */
    READ,
    /** 등록. */
    CREATE,
    /** 수정. */
    UPDATE,
    /** 삭제. */
    DELETE
}
