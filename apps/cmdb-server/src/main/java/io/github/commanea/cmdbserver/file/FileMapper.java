package io.github.commanea.cmdbserver.file;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 파일 정보의 SQL. */
@Mapper
interface FileMapper {

    void insert(StoredFile file);

    Optional<StoredFile> findById(String id);

    Optional<String> findOwnerClassId(String fileId);

    int attach(@Param("id") String id, @Param("objectId") String objectId, @Param("userId") String userId);

    void detachExcept(@Param("objectId") String objectId, @Param("keep") Set<String> keep,
            @Param("now") Instant now);

    List<String> findFieldIds(String fileId);

    int countDetachedFrom(@Param("id") String id, @Param("objectId") String objectId);

    List<StoredFile> findOrphans(@Param("before") Instant before,
            @Param("detachedBefore") Instant detachedBefore, @Param("size") int size);

    int deleteOrphan(String id);
}
