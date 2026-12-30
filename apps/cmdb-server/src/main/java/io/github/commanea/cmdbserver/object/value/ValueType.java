package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import tools.jackson.databind.JsonNode;

/** 자료형 하나의 검사와 변환. 새 자료형은 이 인터페이스를 구현한 빈을 추가한다. */
public interface ValueType {

    /**
     * 맡은 자료형을 알려 준다.
     *
     * @return 자료형
     */
    DataType dataType();

    /**
     * 값을 저장하는 열을 알려 준다.
     *
     * @return 열
     */
    ValueColumn column();

    /**
     * 요청의 값을 검사하고 저장할 형식으로 바꾼다.
     *
     * @param node    비어 있지 않은 값
     * @param field   항목
     * @param context 검사에 필요한 정보
     * @return 저장할 값
     * @throws InvalidValueException 제약에 맞지 않는 경우
     */
    StoredValue read(JsonNode node, ClassField field, ValueContext context);

    /**
     * 저장된 값을 응답 형식으로 바꾼다.
     *
     * @param row 저장된 값
     * @return 응답에 넣을 값
     */
    Object write(ValueRow row);

    /**
     * 검색 조건에 적은 글자를 DB와 비교할 값으로 바꾼다.
     *
     * @param text 검색 조건의 값
     * @return 비교할 값
     * @throws InvalidValueException 자료형에 맞지 않는 경우
     */
    Object operand(String text);
}
