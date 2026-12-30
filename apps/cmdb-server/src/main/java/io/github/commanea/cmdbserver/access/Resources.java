package io.github.commanea.cmdbserver.access;

import java.util.Set;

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
    /** 클래스 자원의 앞부분. 뒤에 클래스 코드나 {@code *}가 온다. */
    public static final String CLASS_PREFIX = "class:";
    /** 모든 클래스. */
    public static final String ALL_CLASSES = CLASS_PREFIX + "*";

    /** 권한에 직접 영향을 주어 {@link #SECURITY}로만 바꿀 수 있는 클래스. */
    private static final Set<String> SENSITIVE_CLASSES = Set.of("User", "Role");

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
     * 권한에 직접 영향을 주는 클래스인지 확인한다.
     *
     * @param classCode 클래스 코드
     * @return 그렇다면 {@code true}
     */
    public static boolean isSensitive(String classCode) {
        return SENSITIVE_CLASSES.contains(classCode);
    }
}
