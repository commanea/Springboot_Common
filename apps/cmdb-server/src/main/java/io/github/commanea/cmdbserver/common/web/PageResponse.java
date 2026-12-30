package io.github.commanea.cmdbserver.common.web;

import java.util.List;

/**
 * 목록의 한 페이지.
 *
 * @param items 이 페이지의 내용
 * @param total 전체 개수
 * @param page  페이지 번호
 * @param size  한 페이지의 개수
 * @param <T>   내용의 형식
 */
public record PageResponse<T>(List<T> items, long total, int page, int size) {

    /**
     * 조건과 결과로 만든다.
     *
     * @param items   내용
     * @param total   전체 개수
     * @param request 조건
     * @param <T>     내용의 형식
     * @return 한 페이지
     */
    public static <T> PageResponse<T> of(List<T> items, long total, PageRequest request) {
        return new PageResponse<>(items, total, request.page(), request.size());
    }
}
