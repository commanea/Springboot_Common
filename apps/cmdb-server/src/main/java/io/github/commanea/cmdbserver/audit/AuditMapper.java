package io.github.commanea.cmdbserver.audit;

import java.util.List;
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

    /**
     * 최근 기록부터 찾는다.
     *
     * @param criteria 조건
     * @return 기록
     */
    List<AuditView> search(AuditCriteria criteria);

    /**
     * 조건에 맞는 기록을 센다.
     *
     * @param criteria 조건
     * @return 개수
     */
    long count(AuditCriteria criteria);
}
