package io.github.commanea.cmdbserver.common.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 페이지 조건.
 *
 * @param page 0부터 시작하는 페이지 번호
 * @param size 한 페이지의 개수. 생략하면 20
 */
public record PageRequest(@Min(0) @Max(100_000) Integer page, @Min(1) @Max(100) Integer size) {

    /** 생략한 값을 기본값으로 채운다. */
    public PageRequest {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }

    /**
     * 건너뛸 행의 개수를 구한다.
     *
     * @return 건너뛸 행의 개수
     */
    public int offset() {
        return page * size;
    }
}
