package io.github.commanea.cmdbserver.object.value;

/**
 * 파일을 화면에 보일 때의 형식.
 *
 * @param id          파일 ID
 * @param name        파일 이름
 * @param contentType 파일 형식
 * @param size        크기(바이트)
 */
public record FileView(String id, String name, String contentType, long size) {
}
