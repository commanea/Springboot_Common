package io.github.commanea.cmdbserver.schema;

import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 속성의 SQL. */
@Mapper
interface AttributeMapper {

    List<Attribute> search(@Param("keyword") String keyword, @Param("dataType") DataType dataType,
            @Param("offset") int offset, @Param("size") int size);

    long count(@Param("keyword") String keyword, @Param("dataType") DataType dataType);

    Optional<Attribute> findById(String id);

    Optional<Attribute> findByCode(String code);

    void insert(@Param("a") Attribute attribute, @Param("actor") String actor);

    int update(@Param("a") Attribute attribute, @Param("actor") String actor);

    int delete(@Param("id") String id, @Param("version") int version);

    int countUses(String id);

    int countByCodeGroup(String codeGroup);
}
