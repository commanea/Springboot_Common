package io.github.commanea.cmdbserver.pack;

import java.util.List;

/**
 * 기본 구성의 응답 형식.
 *
 * @param code        코드
 * @param name        이름
 * @param description 설명
 * @param icon        아이콘 이름
 * @param classes     만드는 클래스의 이름
 * @param installed   모든 클래스가 이미 있는지 여부
 */
record PackView(String code, String name, String description, String icon, List<String> classes, boolean installed) {
}
