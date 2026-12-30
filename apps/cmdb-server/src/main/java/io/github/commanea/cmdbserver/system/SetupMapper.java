package io.github.commanea.cmdbserver.system;

import java.time.Instant;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 기본 데이터를 넣은 단계의 SQL. */
@Mapper
interface SetupMapper {

    Set<Integer> findSteps();

    void insert(@Param("step") int step, @Param("now") Instant now);
}
