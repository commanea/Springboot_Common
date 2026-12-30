package io.github.commanea.cmdbserver.object.value;

/**
 * 가리키는 객체를 화면에 보일 때의 형식.
 *
 * @param id        객체 ID
 * @param name      객체 이름
 * @param classCode 클래스 코드
 */
public record ReferenceView(String id, String name, String classCode) {
}
