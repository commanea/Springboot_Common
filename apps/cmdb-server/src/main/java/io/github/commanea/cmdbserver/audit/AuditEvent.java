package io.github.commanea.cmdbserver.audit;

/** 감사 기록에 남기는 사건. */
public enum AuditEvent {
    /** 로그인. */
    LOGIN("로그인"),
    /** 로그아웃. */
    LOGOUT("로그아웃"),
    /** 이미 쓴 리프레시 토큰이 다시 온 경우. */
    TOKEN_REUSE("토큰 재사용 감지"),
    /** 본인의 비밀번호 변경. */
    PASSWORD_CHANGE("비밀번호 변경"),
    /** 관리자의 비밀번호 초기화. */
    PASSWORD_RESET("비밀번호 발급"),
    /** 권한 거부. */
    ACCESS_DENIED("권한 거부"),
    /** 역할의 권한 변경. */
    GRANT_CHANGE("권한 변경"),
    /** 세션 끊기. */
    SESSION_REVOKE("세션 끊기"),
    /** 계정 잠금 해제. */
    ACCOUNT_UNLOCK("잠금 해제"),
    /** 등록. */
    CREATE("등록"),
    /** 수정. */
    UPDATE("수정"),
    /** 삭제. */
    DELETE("삭제"),
    /** 기본 구성 설치. */
    INSTALL("기본 구성 설치"),
    /** 엑셀 내보내기. */
    EXPORT("엑셀 내보내기"),
    /** 엑셀 가져오기. */
    IMPORT("엑셀 가져오기"),
    /** 2단계 인증을 켬. */
    TWO_FACTOR_ENABLE("2단계 인증 켜기"),
    /** 2단계 인증을 끔. */
    TWO_FACTOR_DISABLE("2단계 인증 끄기"),
    /** 조회 기록을 남기는 클래스의 조회. */
    VIEW("조회"),
    /** 객체에 붙은 파일 내려받기. */
    DOWNLOAD("파일 내려받기"),
    /** 삭제한 객체 되살리기. */
    RESTORE("되살리기");

    private final String label;

    AuditEvent(String label) {
        this.label = label;
    }

    /**
     * 엑셀에 적을 이름을 돌려준다.
     *
     * @return 이름
     */
    public String label() {
        return label;
    }
}
