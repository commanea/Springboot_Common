package io.github.commanea.cmdbserver.schema;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 속성. 자료형과 값의 제약을 정한다.
 *
 * @param id           ID
 * @param code         코드
 * @param name         이름
 * @param description  설명
 * @param dataType     자료형
 * @param refClassId   {@link DataType#CLASS}가 가리키는 클래스의 ID
 * @param refClassCode {@link DataType#CLASS}가 가리키는 클래스의 코드
 * @param codeGroup    {@link DataType#CODE}가 쓰는 코드 그룹
 * @param maxLength    최대 글자 수
 * @param minValue     최솟값
 * @param maxValue     최댓값
 * @param pattern      값 전체가 맞아야 하는 정규식
 * @param system       시스템 속성 여부
 * @param version      수정 횟수
 * @param updatedAt    마지막 수정 시각
 */
public record Attribute(String id, String code, String name, String description, DataType dataType, String refClassId,
        String refClassCode, String codeGroup, Integer maxLength, BigDecimal minValue, BigDecimal maxValue,
        String pattern, boolean system, int version, Instant updatedAt) {
}
