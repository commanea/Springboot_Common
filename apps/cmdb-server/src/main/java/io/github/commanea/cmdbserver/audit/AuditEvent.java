package io.github.commanea.cmdbserver.audit;

/** 감사 기록에 남기는 사건. */
public enum AuditEvent {
    /** 로그인. */
    LOGIN,
    /** 로그아웃. */
    LOGOUT,
    /** 이미 쓴 리프레시 토큰이 다시 온 경우. */
    TOKEN_REUSE,
    /** 본인의 비밀번호 변경. */
    PASSWORD_CHANGE,
    /** 관리자의 비밀번호 초기화. */
    PASSWORD_RESET,
    /** 권한 거부. */
    ACCESS_DENIED,
    /** 역할의 권한 변경. */
    GRANT_CHANGE,
    /** 세션 끊기. */
    SESSION_REVOKE,
    /** 계정 잠금 해제. */
    ACCOUNT_UNLOCK,
    /** 등록. */
    CREATE,
    /** 수정. */
    UPDATE,
    /** 삭제. */
    DELETE,
    /** 기본 구성 설치. */
    INSTALL,
    /** 엑셀 내보내기. */
    EXPORT,
    /** 엑셀 가져오기. */
    IMPORT,
    /** 2단계 인증을 켬. */
    TWO_FACTOR_ENABLE,
    /** 2단계 인증을 끔. */
    TWO_FACTOR_DISABLE
}
