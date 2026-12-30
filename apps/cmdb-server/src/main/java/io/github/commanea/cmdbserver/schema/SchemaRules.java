package io.github.commanea.cmdbserver.schema;

/** 속성과 클래스가 함께 쓰는 규칙. */
final class SchemaRules {

    /** 코드의 정규식. */
    static final String CODE = "[A-Za-z][A-Za-z0-9]{0,49}";
    /** 코드가 틀렸을 때의 문구. */
    static final String CODE_MESSAGE = "영문으로 시작하는 영문과 숫자 50자까지 쓸 수 있습니다.";

    private SchemaRules() {
    }
}
