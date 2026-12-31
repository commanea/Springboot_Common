package io.github.commanea.cmdbserver.object.value;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * DB에서 읽은 값 하나와 화면에 보일 정보.
 *
 * @param objectId     객체 ID
 * @param fieldId      항목 ID
 * @param seq          여러 값의 순서
 * @param textValue    한 줄 텍스트와 예/아니오
 * @param longValue    여러 줄 텍스트
 * @param numberValue  숫자
 * @param timeValue    날짜와 일시
 * @param refObjectId  가리키는 객체의 ID
 * @param refName      가리키는 객체의 이름
 * @param refClassCode 가리키는 객체의 클래스 코드
 * @param fileId       파일 ID
 * @param fileName     파일 이름
 * @param fileType     파일 형식
 * @param fileSize     파일 크기
 */
public record ValueRow(String objectId, String fieldId, int seq, String textValue, String longValue,
        BigDecimal numberValue, Instant timeValue, String refObjectId, String refName, String refClassCode,
        String fileId, String fileName, String fileType, Long fileSize) {

    /**
     * 저장할 때의 형식으로 바꾼다.
     *
     * @return 저장 형식
     */
    public StoredValue toStored() {
        return new StoredValue(textValue, longValue, numberValue, timeValue, refObjectId, fileId);
    }
}
