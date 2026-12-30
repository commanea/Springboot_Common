package io.github.commanea.cmdbserver.graph;

import java.util.List;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 객체 사이의 연결을 읽는 SQL. */
@Mapper
interface GraphMapper {

    /**
     * 연결과 양쪽 객체.
     *
     * @param fromId      가리키는 객체의 ID
     * @param fromName    가리키는 객체의 이름
     * @param fromClassId 가리키는 객체의 클래스
     * @param toId        가리켜지는 객체의 ID
     * @param toName      가리켜지는 객체의 이름
     * @param toClassId   가리켜지는 객체의 클래스
     * @param fieldName   연결한 항목의 이름
     */
    record Link(String fromId, String fromName, String fromClassId, String toId, String toName, String toClassId,
            String fieldName) {
    }

    List<Link> findLinks(@Param("ids") List<String> ids, @Param("classIds") List<String> classIds,
            @Param("hiddenFieldIds") Set<String> hiddenFieldIds,
            @Param("outgoing") boolean outgoing, @Param("size") int size);
}
