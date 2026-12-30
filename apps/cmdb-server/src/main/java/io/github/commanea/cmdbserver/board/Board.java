package io.github.commanea.cmdbserver.board;

import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.value.ReferenceView;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 게시판의 설정.
 *
 * @param id          ID
 * @param name        이름
 * @param description 설명
 * @param enabled     사용 여부
 * @param commentable 댓글을 쓸 수 있는지 여부
 * @param attachable  파일을 붙일 수 있는지 여부
 * @param readRoles   읽을 수 있는 역할의 ID. 비어 있으면 모두
 * @param writeRoles  쓸 수 있는 역할의 ID. 비어 있으면 읽을 수 있는 모두
 */
record Board(String id, String name, String description, boolean enabled, boolean commentable, boolean attachable,
        Set<String> readRoles, Set<String> writeRoles) {

    /** 게시판 클래스의 코드. */
    static final String CLASS_CODE = "Board";

    static Board of(ObjectView view) {
        return new Board(view.id(), view.name(), (String) view.values().get("description"), isOn(view, "enabled"),
                isOn(view, "commentable"), isOn(view, "attachable"), roles(view, "readRoles"),
                roles(view, "writeRoles"));
    }

    private static boolean isOn(ObjectView view, String field) {
        return Boolean.TRUE.equals(view.values().get(field));
    }

    private static Set<String> roles(ObjectView view, String field) {
        return view.values().get(field) instanceof List<?> roles
                ? roles.stream().map(role -> ((ReferenceView) role).id()).collect(Collectors.toSet()) : Set.of();
    }
}
