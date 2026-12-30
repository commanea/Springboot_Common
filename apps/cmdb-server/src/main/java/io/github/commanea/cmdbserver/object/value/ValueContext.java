package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassCatalog;
import java.util.Set;

/**
 * 값을 검사할 때 필요한 정보.
 *
 * @param catalog  모든 클래스
 * @param objectId 저장할 객체의 ID
 * @param linked   이미 연결되어 있어 권한을 다시 확인하지 않는 객체와 파일의 ID
 */
public record ValueContext(ClassCatalog catalog, String objectId, Set<String> linked) {
}
