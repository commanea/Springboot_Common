package io.github.commanea.cmdbserver.graph;

import java.util.List;

/**
 * 객체의 관계도.
 *
 * @param nodes     객체. 첫 번째가 가운데 객체이다
 * @param edges     연결
 * @param truncated 너무 많아 일부만 담았는지 여부
 */
record GraphView(List<Node> nodes, List<Edge> edges, boolean truncated) {

    /**
     * 객체 하나.
     *
     * @param id        객체 ID
     * @param name      이름
     * @param classCode 클래스 코드
     * @param className 클래스 이름
     * @param icon      클래스의 아이콘 이름
     * @param depth     가운데 객체에서 떨어진 단계
     */
    record Node(String id, String name, String classCode, String className, String icon, int depth) {
    }

    /**
     * 연결 하나.
     *
     * @param from      가리키는 객체의 ID
     * @param to        가리켜지는 객체의 ID
     * @param fieldName 연결한 항목의 이름
     */
    record Edge(String from, String to, String fieldName) {
    }
}
