package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.object.value.StoredValue;
import io.github.commanea.cmdbserver.object.value.ValueRow;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 객체와 값의 SQL. */
@Mapper
interface CiObjectMapper {

    List<ObjectRow> search(ObjectCriteria criteria);

    long count(ObjectCriteria criteria);

    Optional<ObjectRow> findById(String id);

    Optional<String> lock(String id);

    List<ValueRow> findValues(@Param("objectIds") List<String> objectIds);

    List<ValueRow> findValuesOfField(String fieldId);

    void insert(@Param("id") String id, @Param("classId") String classId, @Param("name") String name,
            @Param("now") Instant now, @Param("actor") String actor);

    int update(@Param("id") String id, @Param("version") int version, @Param("name") String name,
            @Param("now") Instant now, @Param("actor") String actor);

    void rename(@Param("id") String id, @Param("name") String name);

    int delete(@Param("id") String id, @Param("version") int version);

    void insertValue(@Param("objectId") String objectId, @Param("fieldId") String fieldId, @Param("seq") int seq,
            @Param("value") StoredValue value);

    void deleteValues(@Param("objectId") String objectId, @Param("fieldId") String fieldId);

    void deleteAllValues(String objectId);

    Optional<String> findUniqueOwner(@Param("fieldId") String fieldId, @Param("hash") String hash);

    void insertUnique(@Param("fieldId") String fieldId, @Param("hash") String hash,
            @Param("objectId") String objectId);

    void deleteUnique(@Param("objectId") String objectId, @Param("fieldId") String fieldId);

    void deleteAllUnique(String objectId);

    void deleteUniqueOfField(String fieldId);

    List<ObjectReference> findReferences(@Param("objectId") String objectId, @Param("classIds") List<String> classIds,
            @Param("hiddenFieldIds") Set<String> hiddenFieldIds, @Param("offset") int offset, @Param("size") int size);

    long countReferences(@Param("objectId") String objectId, @Param("classIds") List<String> classIds,
            @Param("hiddenFieldIds") Set<String> hiddenFieldIds);

    int countOtherReferences(String objectId);

    List<String> findReferenceIds(@Param("objectId") String objectId, @Param("fieldCode") String fieldCode);

    void insertHistory(HistoryRow history);

    List<HistoryRow> findHistory(@Param("objectId") String objectId, @Param("offset") int offset,
            @Param("size") int size);

    long countHistory(String objectId);

    List<DeletedObject> findDeleted(@Param("classCodes") List<String> classCodes, @Param("offset") int offset,
            @Param("size") int size);

    long countDeleted(@Param("classCodes") List<String> classCodes);
}
