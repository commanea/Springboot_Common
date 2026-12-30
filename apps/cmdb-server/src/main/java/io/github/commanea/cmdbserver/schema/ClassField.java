package io.github.commanea.cmdbserver.schema;

import java.math.BigDecimal;

/**
 * 클래스의 항목. 속성에 이름을 붙인 것으로, 속성의 제약을 함께 가진다.
 *
 * @param id            ID
 * @param classId       항목을 정의한 클래스의 ID
 * @param classCode     항목을 정의한 클래스의 코드
 * @param code          코드
 * @param name          이름
 * @param title         객체의 이름으로 쓰는 대표 항목인지 여부
 * @param required      필수 여부
 * @param unique        중복 금지 여부
 * @param multiple      값을 여러 개 가질 수 있는지 여부
 * @param searchable    검색어로 찾을 항목인지 여부
 * @param listed        목록에 보일 항목인지 여부
 * @param restricted    따로 권한을 받은 역할만 보고 고칠 수 있는 항목인지 여부
 * @param system        시스템 항목 여부
 * @param sortOrder     순서
 * @param attributeId   속성 ID
 * @param attributeName 속성 이름
 * @param dataType      자료형
 * @param refClassCode  가리키는 클래스의 코드
 * @param codeGroup     코드 그룹
 * @param maxLength     최대 글자 수
 * @param minValue      최솟값
 * @param maxValue      최댓값
 * @param pattern       정규식
 */
public record ClassField(String id, String classId, String classCode, String code, String name, boolean title,
        boolean required, boolean unique, boolean multiple, boolean searchable, boolean listed, boolean restricted,
        boolean system, int sortOrder, String attributeId, String attributeName, DataType dataType,
        String refClassCode, String codeGroup, Integer maxLength, BigDecimal minValue, BigDecimal maxValue,
        String pattern) {
}
