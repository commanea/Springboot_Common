package io.github.commanea.cmdbserver.schema;

import java.time.Instant;

/**
 * 클래스. 항목은 {@link ClassCatalog#fields(CiClass)}로 구한다.
 *
 * @param id            ID
 * @param code          코드
 * @param name          이름
 * @param description   설명
 * @param icon          화면의 아이콘 이름
 * @param parentId      상위 클래스의 ID
 * @param abstractClass 객체를 만들 수 없는 클래스인지 여부
 * @param system        시스템 클래스 여부
 * @param sortOrder     순서
 * @param readAudited   조회할 때마다 감사 기록을 남기는지 여부
 * @param version       수정 횟수
 * @param updatedAt     마지막 수정 시각
 */
public record CiClass(String id, String code, String name, String description, String icon, String parentId,
        boolean abstractClass, boolean system, int sortOrder, boolean readAudited, int version,
        Instant updatedAt) {
}
