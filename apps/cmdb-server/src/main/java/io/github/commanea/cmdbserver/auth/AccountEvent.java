package io.github.commanea.cmdbserver.auth;

/**
 * 계정에 일어난, 본인이 알아야 하는 일.
 *
 * @param userId 사용자 ID
 * @param type   종류
 */
record AccountEvent(String userId, Type type) {

    /** 일의 종류. */
    enum Type {
        /** 비밀번호가 바뀌거나 새로 발급됨. */
        PASSWORD_CHANGED("비밀번호가 바뀌었습니다", "비밀번호가 바뀌어 모든 기기에서 로그아웃되었습니다."),
        /** 비밀번호나 코드를 여러 번 틀려 잠김. */
        LOCKED("계정이 잠겼습니다", "비밀번호나 인증 코드를 여러 번 틀려 계정을 잠시 잠갔습니다."),
        /** 2단계 인증이 꺼짐. */
        TWO_FACTOR_DISABLED("2단계 인증이 꺼졌습니다", "이제 비밀번호만으로 로그인할 수 있습니다."),
        /** 복구 코드를 씀. */
        RECOVERY_CODE_USED("복구 코드를 썼습니다", "인증 앱 대신 복구 코드로 본인 확인을 했습니다. 남은 복구 코드를 확인해 주세요.");

        private final String subject;
        private final String message;

        Type(String subject, String message) {
            this.subject = subject;
            this.message = message;
        }

        /**
         * 메일의 제목을 돌려준다.
         *
         * @return 제목
         */
        String subject() {
            return subject;
        }

        /**
         * 메일의 내용을 돌려준다.
         *
         * @return 내용
         */
        String message() {
            return message;
        }
    }
}
