package io.github.commanea.cmdbserver.board;

import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 글의 등록과 수정 요청. 제목과 본문은 클래스의 항목 규칙으로 검사한다.
 *
 * @param title   제목
 * @param content 본문 HTML
 * @param notice  공지 여부
 * @param files   첨부할 파일의 ID
 * @param version 조회할 때 받은 수정 횟수. 수정할 때만 쓴다
 */
record PostRequest(String title, String content, boolean notice, @Size(max = 20) List<String> files, int version) {

    PostRequest {
        files = files == null ? List.of() : files;
    }
}
