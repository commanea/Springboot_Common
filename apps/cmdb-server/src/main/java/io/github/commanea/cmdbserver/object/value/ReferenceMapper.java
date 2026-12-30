package io.github.commanea.cmdbserver.object.value;

import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 참조할 객체를 확인하는 SQL. */
@Mapper
interface ReferenceMapper {

    /**
     * 객체가 속한 클래스를 찾는다.
     *
     * @param objectId 객체 ID
     * @return 클래스 ID
     */
    Optional<String> findClassId(String objectId);

    /**
     * 사용 중인 공통 코드인지 확인한다.
     *
     * @param objectId  코드 객체의 ID
     * @param groupCode 코드 그룹
     * @return 맞으면 1, 아니면 0
     */
    int countActiveCode(@Param("objectId") String objectId, @Param("groupCode") String groupCode);
}
