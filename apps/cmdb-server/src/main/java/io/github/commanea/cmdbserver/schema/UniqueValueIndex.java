package io.github.commanea.cmdbserver.schema;

/** 중복 금지 항목의 색인을 관리한다. 값의 형식을 아는 객체 쪽에서 구현한다. */
public interface UniqueValueIndex {

    /**
     * 저장된 값으로 색인을 새로 만든다.
     *
     * @param field 중복 금지로 바뀐 항목
     * @return 겹치는 값이 없으면 {@code true}
     */
    boolean rebuild(ClassField field);

    /**
     * 항목의 색인을 지운다.
     *
     * @param fieldId 항목 ID
     */
    void clear(String fieldId);
}
