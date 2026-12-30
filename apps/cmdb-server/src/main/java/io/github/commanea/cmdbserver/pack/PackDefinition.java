package io.github.commanea.cmdbserver.pack;

import io.github.commanea.cmdbserver.schema.AttributeRequest;
import java.util.List;
import java.util.Map;

/**
 * 한 번에 설치하는 클래스 묶음. {@code packs} 폴더의 JSON 파일에서 읽는다.
 *
 * @param code        코드
 * @param name        이름
 * @param description 설명
 * @param icon        아이콘 이름
 * @param codeGroups  공통 코드
 * @param attributes  속성. 클래스에서 쓰는 것만 만든다
 * @param classes     클래스. 서로 참조하는 순서는 설치할 때 맞춘다
 * @param widgets     대시보드 위젯의 항목 코드별 값
 */
record PackDefinition(String code, String name, String description, String icon, List<CodeGroup> codeGroups,
        List<AttributeRequest> attributes, List<PackClass> classes, List<Map<String, Object>> widgets) {

    /**
     * 공통 코드 그룹.
     *
     * @param code  그룹 코드
     * @param name  이름
     * @param codes 코드
     */
    record CodeGroup(String code, String name, List<CodeValue> codes) {
    }

    /**
     * 공통 코드.
     *
     * @param value 코드 값
     * @param name  이름
     */
    record CodeValue(String value, String name) {
    }

    /**
     * 클래스.
     *
     * @param code          코드
     * @param name          이름
     * @param icon          아이콘 이름
     * @param description   설명
     * @param parentCode    상위 클래스의 코드
     * @param abstractClass 추상 클래스 여부
     * @param sortOrder     순서
     * @param fields        항목
     */
    record PackClass(String code, String name, String icon, String description, String parentCode,
            boolean abstractClass, int sortOrder, List<PackField> fields) {
    }

    /**
     * 클래스의 항목.
     *
     * @param code       코드
     * @param name       이름
     * @param attribute  속성 코드
     * @param title      대표 항목 여부
     * @param required   필수 여부
     * @param unique     중복 금지 여부
     * @param multiple   여러 값 여부
     * @param searchable 검색 여부
     * @param listed     목록 표시 여부
     */
    record PackField(String code, String name, String attribute, boolean title, boolean required, boolean unique,
            boolean multiple, boolean searchable, boolean listed) {
    }
}
