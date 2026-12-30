package io.github.commanea.cmdbserver.dashboard;

import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 위젯의 수와 합계를 구하는 SQL. */
@Mapper
interface DashboardMapper {

    /**
     * 값 하나의 결과.
     *
     * @param itemKey  나눈 값. 객체의 ID, 글자, 클래스 ID 중 하나이다
     * @param itemName 가리키는 객체의 이름
     * @param amount   수나 합계
     */
    record Row(String itemKey, String itemName, BigDecimal amount) {
    }

    /** 나누는 기준. */
    enum GroupBy {
        /** 클래스. */
        CLASS,
        /** 글자 값. */
        TEXT,
        /** 가리키는 객체. */
        REFERENCE
    }

    BigDecimal total(@Param("classIds") List<String> classIds, @Param("sumFieldId") String sumFieldId);

    List<Row> group(@Param("classIds") List<String> classIds, @Param("groupBy") GroupBy groupBy,
            @Param("groupFieldId") String groupFieldId, @Param("sumFieldId") String sumFieldId,
            @Param("size") int size);
}
