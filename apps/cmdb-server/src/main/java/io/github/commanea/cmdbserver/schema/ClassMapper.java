package io.github.commanea.cmdbserver.schema;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 클래스와 항목의 SQL. */
@Mapper
interface ClassMapper {

    List<CiClass> findAll();

    List<ClassField> findAllFields();

    void insert(@Param("c") CiClass ciClass, @Param("actor") String actor);

    int update(@Param("c") CiClass ciClass, @Param("actor") String actor);

    int delete(@Param("id") String id, @Param("version") int version);

    void insertField(ClassField field);

    void updateField(ClassField field);

    void deleteField(String id);

    void deleteFieldsOf(String classId);

    int countObjects(String classId);

    int countReferencingAttributes(String classId);

    int countValues(String fieldId);

    int countExtraValues(String fieldId);
}
