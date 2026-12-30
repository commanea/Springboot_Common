package io.github.commanea.cmdbserver.object;

/**
 * 어떤 객체를 가리키고 있는 다른 객체.
 *
 * @param id        가리키는 쪽의 객체 ID
 * @param name      이름
 * @param classCode 클래스 코드
 * @param className 클래스 이름
 * @param fieldName 연결한 항목의 이름
 */
public record ObjectReference(String id, String name, String classCode, String className, String fieldName) {
}
