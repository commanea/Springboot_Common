package io.github.commanea.cmdbserver.system;

import io.github.commanea.cmdbserver.schema.AttributeRequest;
import io.github.commanea.cmdbserver.schema.ClassRequest;
import io.github.commanea.cmdbserver.schema.ClassRequest.FieldRequest;
import io.github.commanea.cmdbserver.schema.DataType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** 첫 실행 때 만드는 속성과 클래스의 정의. */
final class SystemClasses {

    /** 다른 클래스를 가리키지 않아 먼저 만들 수 있는 속성. */
    static final List<AttributeRequest> BASIC_ATTRIBUTES = List.of(
            text("text", "짧은 글", 200, null),
            text("codeText", "코드", 50, "[A-Za-z0-9_]+"),
            text("loginIdText", "로그인 ID", 50, "[a-z0-9][a-z0-9._-]{2,49}"),
            text("emailText", "이메일", 200, "[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
            text("phoneText", "전화번호", 30, "[0-9+() -]{7,30}"),
            text("pathText", "화면 경로", 200, "/[A-Za-z0-9/_-]*"),
            basic("longText", "긴 글", DataType.LONG_TEXT),
            basic("number", "숫자", DataType.NUMBER),
            basic("yesNo", "예/아니오", DataType.BOOLEAN),
            basic("date", "날짜", DataType.DATE),
            basic("dateTime", "일시", DataType.DATETIME),
            basic("file", "파일", DataType.FILE),
            new AttributeRequest("sortNumber", "순서", null, DataType.NUMBER, null, null, null,
                    BigDecimal.ZERO, new BigDecimal(9999), null, 0));

    private SystemClasses() {
    }

    /**
     * 다른 클래스를 가리키는 속성을 만든다.
     *
     * @param classCode 가리킬 클래스
     * @param name      이름
     * @return 속성
     */
    static AttributeRequest reference(String classCode, String name) {
        return new AttributeRequest("ref" + classCode, name, null, DataType.CLASS, classCode, null, null, null, null,
                null, 0);
    }

    /**
     * 역할 클래스를 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest role(Map<String, String> ids) {
        return ciClass("Role", "역할", "shield", 20, List.of(
                title(ids, "name", "역할명", true),
                field(ids, "description", "설명", "text", false, true)));
    }

    /**
     * 부서 클래스를 만든다. 상위 부서는 {@link #parent}로 나중에 더한다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest department(Map<String, String> ids) {
        return ciClass("Department", "부서", "network", 30, List.of(
                title(ids, "name", "부서명", false),
                unique(ids, "departmentCode", "부서 코드", "codeText"),
                field(ids, "sortOrder", "순서", "sortNumber", false, true)));
    }

    /**
     * 코드 그룹 클래스를 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest codeGroup(Map<String, String> ids) {
        return ciClass("CodeGroup", "코드 그룹", "folder", 40, List.of(
                title(ids, "name", "그룹명", false),
                unique(ids, "groupCode", "그룹 코드", "codeText"),
                field(ids, "description", "설명", "text", false, true)));
    }

    /**
     * 코드 클래스를 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest code(Map<String, String> ids) {
        return ciClass("Code", "코드", "tag", 50, List.of(
                title(ids, "name", "코드명", false),
                field(ids, "codeGroup", "코드 그룹", "refCodeGroup", true, true),
                field(ids, "codeValue", "코드 값", "codeText", true, true),
                field(ids, "sortOrder", "순서", "sortNumber", false, true),
                field(ids, "enabled", "사용", "yesNo", true, true)));
    }

    /**
     * 사용자 클래스를 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest user(Map<String, String> ids) {
        return ciClass("User", "사용자", "user", 10, List.of(
                title(ids, "name", "이름", false),
                unique(ids, "loginId", "로그인 ID", "loginIdText"),
                field(ids, "department", "부서", "refDepartment", false, true),
                field(ids, "position", "직위", "codePosition", false, true),
                field(ids, "email", "이메일", "emailText", false, true),
                field(ids, "phone", "전화번호", "phoneText", false, false),
                new FieldRequest(null, "roles", "역할", ids.get("refRole"), false, false, false, true, false, true),
                field(ids, "enabled", "사용", "yesNo", true, true)));
    }

    /**
     * 메뉴 클래스를 만든다. 상위 메뉴는 {@link #parent}로 나중에 더한다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest menu(Map<String, String> ids) {
        return ciClass("Menu", "메뉴", "menu", 60, List.of(
                title(ids, "name", "메뉴명", false),
                field(ids, "path", "화면 경로", "pathText", false, true),
                field(ids, "icon", "아이콘", "codeText", false, false),
                field(ids, "resource", "필요한 권한", "text", false, true),
                field(ids, "sortOrder", "순서", "sortNumber", false, true),
                field(ids, "enabled", "사용", "yesNo", true, true)));
    }

    /**
     * 상위 객체를 가리키는 항목을 만든다.
     *
     * @param ids       속성 코드별 ID
     * @param name      이름
     * @param attribute 속성 코드
     * @return 항목
     */
    static FieldRequest parent(Map<String, String> ids, String name, String attribute) {
        return field(ids, "parent", name, attribute, false, true);
    }

    private static AttributeRequest text(String code, String name, int maxLength, String pattern) {
        return new AttributeRequest(code, name, null, DataType.TEXT, null, null, maxLength, null, null, pattern, 0);
    }

    private static AttributeRequest basic(String code, String name, DataType type) {
        return new AttributeRequest(code, name, null, type, null, null, null, null, null, null, 0);
    }

    private static ClassRequest ciClass(String code, String name, String icon, int order, List<FieldRequest> fields) {
        return new ClassRequest(code, name, null, icon, null, false, order, fields, 0);
    }

    private static FieldRequest title(Map<String, String> ids, String code, String name, boolean unique) {
        return new FieldRequest(null, code, name, ids.get("text"), true, true, unique, false, true, true);
    }

    private static FieldRequest unique(Map<String, String> ids, String code, String name, String attribute) {
        return new FieldRequest(null, code, name, ids.get(attribute), false, true, true, false, true, true);
    }

    private static FieldRequest field(Map<String, String> ids, String code, String name, String attribute,
            boolean required, boolean listed) {
        return new FieldRequest(null, code, name, ids.get(attribute), false, required, false, false, false, listed);
    }
}
