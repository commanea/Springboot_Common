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
            text("text", "한 줄 텍스트", 200, null),
            text("codeText", "코드", 50, "[A-Za-z0-9_]+"),
            text("loginIdText", "로그인 ID", 50, "[a-z0-9][a-z0-9._-]{2,49}"),
            text("emailText", "이메일", 200, "[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
            text("phoneText", "전화번호", 30, "[0-9+() -]{7,30}"),
            text("pathText", "화면 경로", 200, "/[A-Za-z0-9/_-]*"),
            basic("longText", "여러 줄 텍스트", DataType.LONG_TEXT),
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
                multiple(ids, "roles", "역할", "refRole", true),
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

    /** 서식 있는 텍스트. */
    static final AttributeRequest RICH_TEXT = new AttributeRequest("richText", "서식 있는 텍스트", null,
            DataType.RICH_TEXT, null, null, 100_000, null, null, null, 0);

    /** 댓글처럼 한 문단 정도의 글. */
    static final AttributeRequest PARAGRAPH = text("paragraph", "설명 텍스트", 1000, null);

    /**
     * 게시판 클래스를 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest board(Map<String, String> ids) {
        return ciClass("Board", "게시판", "clipboard", 70, List.of(
                title(ids, "name", "게시판명", true),
                field(ids, "description", "설명", "text", false, true),
                multiple(ids, "readRoles", "읽을 역할", "refRole", true),
                multiple(ids, "writeRoles", "쓸 역할", "refRole", true),
                field(ids, "commentable", "댓글 허용", "yesNo", true, true),
                field(ids, "attachable", "첨부 허용", "yesNo", true, true),
                field(ids, "sortOrder", "순서", "sortNumber", false, true),
                field(ids, "enabled", "사용", "yesNo", true, true)));
    }

    /**
     * 글 클래스를 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest post(Map<String, String> ids) {
        return ciClass("Post", "게시글", "file-text", 80, List.of(
                title(ids, "title", "제목", false),
                field(ids, "board", "게시판", "refBoard", true, true),
                new FieldRequest(null, "content", "본문", ids.get("richText"),
                        false, true, false, false, true, false, false),
                field(ids, "notice", "공지", "yesNo", false, true),
                multiple(ids, "files", "첨부", "file", false)));
    }

    /**
     * 댓글 클래스를 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest comment(Map<String, String> ids) {
        return ciClass("Comment", "댓글", "message-square", 90, List.of(
                new FieldRequest(null, "content", "내용", ids.get("paragraph"),
                        true, true, false, false, true, true, false),
                field(ids, "post", "게시글", "refPost", true, true)));
    }

    /** 위젯의 모양. */
    static final AttributeRequest WIDGET_VIEW = text("widgetView", "위젯 모양", 20, "NUMBER|BAR|RECENT|DUE|SHORTAGE");

    /**
     * 첫 화면의 위젯 클래스를 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 클래스
     */
    static ClassRequest widget(Map<String, String> ids) {
        return ciClass("Widget", "대시보드 위젯", "layout-dashboard", 100, List.of(
                title(ids, "name", "위젯명", false),
                field(ids, "target", "대상 개체유형", "codeText", true, true),
                field(ids, "view", "모양", "widgetView", true, true),
                field(ids, "groupField", "나눌 항목", "codeText", false, true),
                field(ids, "sumField", "합계 항목", "codeText", false, true),
                field(ids, "sortOrder", "순서", "sortNumber", false, true),
                field(ids, "enabled", "사용", "yesNo", true, true)));
    }

    /**
     * 위젯이 조건에 맞는 객체를 알리는 데 쓰는 항목을 만든다.
     *
     * @param ids 속성 코드별 ID
     * @return 항목
     */
    static List<FieldRequest> alertFields(Map<String, String> ids) {
        return List.of(
                field(ids, "watchField", "살필 항목", "codeText", false, false),
                field(ids, "limitField", "기준 항목", "codeText", false, false),
                field(ids, "days", "며칠 전부터", "sortNumber", false, false),
                multiple(ids, "mailRoles", "메일을 받을 역할", "refRole", false));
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
        return new ClassRequest(code, name, null, icon, null, false, order, code.equals("User"), fields, 0);
    }

    private static FieldRequest title(Map<String, String> ids, String code, String name, boolean unique) {
        return new FieldRequest(null, code, name, ids.get("text"), true, true, unique, false, true, true, false);
    }

    private static FieldRequest unique(Map<String, String> ids, String code, String name, String attribute) {
        return new FieldRequest(null, code, name, ids.get(attribute), false, true, true, false, true, true, false);
    }

    private static FieldRequest multiple(Map<String, String> ids, String code, String name, String attribute,
            boolean listed) {
        return new FieldRequest(null, code, name, ids.get(attribute), false, false, false, true, false, listed, false);
    }

    private static FieldRequest field(Map<String, String> ids, String code, String name, String attribute,
            boolean required, boolean listed) {
        return new FieldRequest(null, code, name, ids.get(attribute), false, required, false, false, false, listed,
                false);
    }
}
