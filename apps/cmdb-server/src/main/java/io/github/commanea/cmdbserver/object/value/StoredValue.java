package io.github.commanea.cmdbserver.object.value;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * DB에 저장할 값 하나. 자료형에 맞는 열에만 값이 있다.
 *
 * @param textValue   한 줄 텍스트와 예/아니오. 서식 있는 텍스트이면 검색에 쓸 앞부분
 * @param longValue   여러 줄 텍스트와 서식 있는 텍스트
 * @param numberValue 숫자
 * @param timeValue   날짜와 일시
 * @param refObjectId 가리키는 객체의 ID
 * @param fileId      파일 ID
 */
public record StoredValue(String textValue, String longValue, BigDecimal numberValue, Instant timeValue,
        String refObjectId, String fileId) {

    static StoredValue ofText(String value) {
        return new StoredValue(value, null, null, null, null, null);
    }

    static StoredValue ofLongText(String value) {
        return new StoredValue(null, value, null, null, null, null);
    }

    static StoredValue ofRichText(String html, String plain) {
        return new StoredValue(plain, html, null, null, null, null);
    }

    static StoredValue ofNumber(BigDecimal value) {
        return new StoredValue(null, null, value, null, null, null);
    }

    static StoredValue ofTime(Instant value) {
        return new StoredValue(null, null, null, value, null, null);
    }

    static StoredValue ofReference(String objectId) {
        return new StoredValue(null, null, null, null, objectId, null);
    }

    static StoredValue ofFile(String fileId) {
        return new StoredValue(null, null, null, null, null, fileId);
    }
}
