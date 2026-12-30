package io.github.commanea.cmdbserver.access;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 역할에 준 권한의 SQL. */
@Mapper
public interface GrantMapper {

    /**
     * 역할의 권한을 조회한다.
     *
     * @param roleId 역할 ID
     * @return 권한
     */
    List<Grant> findByRole(String roleId);

    /**
     * 사용자가 모든 역할에서 받은 권한을 조회한다.
     *
     * @param userId 사용자 ID
     * @return 겹치지 않는 권한
     */
    List<Grant> findByUser(String userId);

    /**
     * 역할에 권한을 추가한다.
     *
     * @param roleId 역할 ID
     * @param grant  권한
     */
    void insert(@Param("roleId") String roleId, @Param("grant") Grant grant);

    /**
     * 역할의 권한을 모두 지운다.
     *
     * @param roleId 역할 ID
     */
    void deleteByRole(String roleId);

    /**
     * 자원에 준 권한을 모두 지운다.
     *
     * @param resource 자원 이름
     */
    void deleteByResource(String resource);

    /**
     * 로그인할 수 있는 관리자의 수를 센다.
     *
     * @return 비밀번호가 있고 사용 중인 관리자의 수
     */
    int countActiveAdministrators();

    /** 관리자 구성을 바꾸는 작업이 차례로 실행되도록 트랜잭션이 끝날 때까지 잠근다.
     *
     * @return 잠근 행의 이름
     */
    String lockSystem();
}
