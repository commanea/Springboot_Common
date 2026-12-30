package io.github.commanea.cmdbserver.dashboard;

import java.math.BigDecimal;
import java.time.Instant;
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

    /**
     * 살피는 조건에 맞는 객체.
     *
     * @param id          객체 ID
     * @param classId     클래스 ID
     * @param name        이름
     * @param timeValue   살핀 날짜나 일시
     * @param numberValue 살핀 숫자
     * @param limitValue  기준 숫자
     */
    record WatchRow(String id, String classId, String name, Instant timeValue, BigDecimal numberValue,
            BigDecimal limitValue) {
    }

    /**
     * 살피는 조건. 기준 항목이 있으면 숫자를 견주고, 없으면 기간에 드는지 본다.
     *
     * @param classIds     대상 클래스
     * @param watchFieldId 살필 항목
     * @param limitFieldId 기준 항목. 없으면 {@code null}
     * @param from         기간의 시작
     * @param until        기간의 끝. 이 시각까지 들어간다
     */
    record WatchCriteria(List<String> classIds, String watchFieldId, String limitFieldId, Instant from,
            Instant until) {
    }

    /**
     * 메일을 받을 사용자.
     *
     * @param userId 사용자 ID
     * @param email  이메일
     */
    record Recipient(String userId, String email) {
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

    List<WatchRow> findWatched(@Param("c") WatchCriteria criteria, @Param("size") int size);

    long countWatched(@Param("c") WatchCriteria criteria);

    List<Recipient> findRecipients(@Param("roleIds") List<String> roleIds);

    List<String> findSent(String widgetId);

    void insertSent(@Param("widgetId") String widgetId, @Param("objectId") String objectId,
            @Param("now") Instant now);

    void deleteSent(@Param("widgetId") String widgetId, @Param("objectId") String objectId);
}
