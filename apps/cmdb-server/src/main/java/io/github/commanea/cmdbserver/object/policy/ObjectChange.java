package io.github.commanea.cmdbserver.object.policy;

import io.github.commanea.cmdbserver.object.ChangeType;
import io.github.commanea.cmdbserver.object.value.StoredValue;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import java.util.List;
import java.util.Map;

/**
 * 저장하거나 삭제하려는 객체의 앞뒤 값.
 *
 * @param type     변경의 종류
 * @param catalog  모든 클래스
 * @param ciClass  객체의 클래스
 * @param objectId 객체 ID
 * @param before   바꾸기 전의 항목 코드별 값. 등록이면 비어 있다
 * @param after    바꾼 뒤의 항목 코드별 값. 삭제이면 비어 있다
 */
public record ObjectChange(ChangeType type, ClassCatalog catalog, CiClass ciClass, String objectId,
        Map<String, List<StoredValue>> before, Map<String, List<StoredValue>> after) {

    /**
     * 가리키는 객체의 ID를 꺼낸다.
     *
     * @param values    {@link #before()} 또는 {@link #after()}
     * @param fieldCode 항목 코드
     * @return 객체 ID
     */
    public static List<String> references(Map<String, List<StoredValue>> values, String fieldCode) {
        return values.getOrDefault(fieldCode, List.of()).stream().map(StoredValue::refObjectId).toList();
    }

    /**
     * 글을 꺼낸다.
     *
     * @param values    {@link #before()} 또는 {@link #after()}
     * @param fieldCode 항목 코드
     * @return 첫 번째 값. 없으면 {@code null}
     */
    public static String text(Map<String, List<StoredValue>> values, String fieldCode) {
        return values.getOrDefault(fieldCode, List.of()).stream().map(StoredValue::textValue).findFirst().orElse(null);
    }
}
