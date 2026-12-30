package io.github.commanea.cmdbserver.access;

import java.util.Map;
import java.util.Optional;

/** 권한을 줄 수 있는 자원의 이름. */
public final class Resources {

    /** 전체. 관리자 역할에만 있다. */
    public static final String ALL = "*";
    /** 속성과 클래스. */
    public static final String SCHEMA = "schema";
    /** 사용자, 역할, 권한 부여, 비밀번호 초기화. */
    public static final String SECURITY = "security";
    /** 감사 기록. 조회만 할 수 있다. */
    public static final String AUDIT = "audit";
    /** 게시판, 모든 글과 댓글. */
    public static final String BOARD = "board";
    /** 클래스 자원의 앞부분. 뒤에 클래스 코드나 {@code *}가 온다. */
    public static final String CLASS_PREFIX = "class:";
    /** 모든 클래스. */
    public static final String ALL_CLASSES = CLASS_PREFIX + "*";

    /** 제한한 항목의 앞부분. 뒤에 항목의 ID가 온다. */
    public static final String FIELD_PREFIX = "field:";

    /** 클래스 권한 대신 전용 자원으로 바꾸는 클래스와 그 자원. */
    private static final Map<String, String> DEDICATED = Map.of("User", SECURITY, "Role", SECURITY,
            "Board", BOARD, "Post", BOARD, "Comment", BOARD);

    private Resources() {
    }

    /**
     * 클래스의 자원 이름을 만든다.
     *
     * @param classCode 클래스 코드
     * @return 자원 이름
     */
    public static String ofClass(String classCode) {
        return CLASS_PREFIX + classCode;
    }

    /**
     * 제한한 항목의 자원 이름을 만든다.
     *
     * @param fieldId 항목 ID
     * @return 자원 이름
     */
    public static String ofField(String fieldId) {
        return FIELD_PREFIX + fieldId;
    }

    /**
     * 클래스를 다루는 전용 자원을 찾는다. 이런 클래스는 클래스 권한으로 조회만 할 수 있다.
     *
     * @param classCode 클래스 코드
     * @return 자원 이름. 클래스 권한으로 다루는 보통 클래스이면 비어 있다
     */
    public static Optional<String> dedicated(String classCode) {
        return Optional.ofNullable(DEDICATED.get(classCode));
    }
}
