package io.github.commanea.cmdbserver.file;

/** 클래스 권한이 없어도 파일을 받을 수 있는 경우를 정한다. 권한 규칙이 다른 기능은 빈으로 등록한다. */
public interface FileReadRule {

    /**
     * 파일이 붙은 객체를 볼 수 있는지 확인한다.
     *
     * @param classCode 객체의 클래스 코드
     * @param objectId  객체 ID
     * @return 볼 수 있으면 {@code true}. 맡은 클래스가 아니면 {@code false}
     */
    boolean canRead(String classCode, String objectId);
}
