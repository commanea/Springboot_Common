package io.github.commanea.cmdbserver.object;

import java.time.Instant;

/**
 * DB에 저장하는 변경 이력.
 *
 * @param id            ID
 * @param objectId      객체 ID
 * @param classCode     클래스 코드
 * @param objectName    그때의 객체 이름
 * @param actionType    한 일
 * @param objectVersion 그때의 수정 횟수
 * @param snapshot      바꾼 뒤의 모든 값(JSON). 삭제는 지우기 전의 값
 * @param changedAt     시각
 * @param changedBy     사용자 ID
 * @param changedByName 그때의 사용자 이름
 */
record HistoryRow(String id, String objectId, String classCode, String objectName, ChangeType actionType,
        int objectVersion, String snapshot, Instant changedAt, String changedBy, String changedByName) {
}
