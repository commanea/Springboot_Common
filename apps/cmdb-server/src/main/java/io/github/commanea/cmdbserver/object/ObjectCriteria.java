package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.object.value.ValueColumn;
import java.util.List;

/**
 * 객체 목록의 검색 조건.
 *
 * @param classIds      조회할 클래스
 * @param keyword       검색어. {@code LIKE} 형식
 * @param keywordFields 검색어로 찾을 항목
 * @param conditions    모두 만족해야 하는 조건
 * @param sort          정렬
 * @param offset        건너뛸 개수
 * @param size          가져올 개수
 */
record ObjectCriteria(List<String> classIds, String keyword, List<String> keywordFields, List<Condition> conditions,
        Sort sort, int offset, int size) {

    /** 비교 방법. */
    enum Operator {
        /** 같음. */
        EQ,
        /** 포함. */
        CONTAINS,
        /** 이상. */
        GTE,
        /** 이하. */
        LTE
    }

    /**
     * 항목 하나의 조건.
     *
     * @param fieldId  항목 ID
     * @param column   비교할 열
     * @param operator 비교 방법
     * @param operand  비교할 값
     */
    record Condition(String fieldId, ValueColumn column, Operator operator, Object operand) {
    }

    /** 정렬에 쓸 기준. */
    enum SortKey {
        /** 이름. */
        NAME,
        /** 등록 시각. */
        CREATED_AT,
        /** 수정 시각. */
        UPDATED_AT,
        /** 항목의 값. */
        FIELD
    }

    /**
     * 정렬.
     *
     * @param key        기준
     * @param fieldId    {@link SortKey#FIELD}일 때의 항목 ID
     * @param column     {@link SortKey#FIELD}일 때의 열
     * @param descending 내림차순 여부
     */
    record Sort(SortKey key, String fieldId, ValueColumn column, boolean descending) {
    }
}
