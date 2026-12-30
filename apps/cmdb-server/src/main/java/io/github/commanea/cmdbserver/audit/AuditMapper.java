package io.github.commanea.cmdbserver.audit;

import org.apache.ibatis.annotations.Mapper;

/** 감사 기록의 SQL. 수정과 삭제는 제공하지 않는다. */
@Mapper
interface AuditMapper {

    /**
     * 기록을 추가한다.
     *
     * @param entry 기록
     */
    void insert(AuditEntry entry);
}
