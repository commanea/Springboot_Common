package io.github.commanea.cmdbserver.excel;

import java.util.List;

/**
 * 가져온 결과. 틀린 곳이 있으면 아무것도 저장하지 않는다.
 *
 * @param saved     저장했는지 여부. 검사만 했거나 틀린 곳이 있으면 {@code false}
 * @param created   등록하는 객체의 수
 * @param updated   수정하는 객체의 수
 * @param unchanged 바뀌지 않아 건너뛴 행의 수
 * @param errors    틀린 곳
 */
record ImportResult(boolean saved, int created, int updated, int unchanged, List<RowError> errors) {

    /**
     * 틀린 곳 하나.
     *
     * @param row     엑셀의 행 번호. 1부터 센다
     * @param column  열 제목. 행 전체의 오류이면 {@code null}
     * @param message 문구
     */
    record RowError(int row, String column, String message) {
    }
}
