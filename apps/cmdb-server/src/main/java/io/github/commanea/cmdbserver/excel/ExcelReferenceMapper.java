package io.github.commanea.cmdbserver.excel;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 참조를 이름표로 바꾸고 이름표로 찾는 SQL. */
@Mapper
interface ExcelReferenceMapper {

    /**
     * 객체의 중복 금지 항목의 값.
     *
     * @param objectId 객체 ID
     * @param text     값
     */
    record KeyText(String objectId, String text) {
    }

    List<KeyText> findTexts(@Param("fieldIds") List<String> fieldIds, @Param("objectIds") List<String> objectIds);

    List<String> findByText(@Param("fieldIds") List<String> fieldIds, @Param("classIds") List<String> classIds,
            @Param("text") String text);

    List<String> findByName(@Param("classIds") List<String> classIds, @Param("name") String name);
}
