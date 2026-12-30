package io.github.commanea.cmdbserver.auth;

import java.time.Instant;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 로그인 세션의 SQL. */
@Mapper
interface LoginSessionMapper {

    void insert(LoginSession session);

    Optional<LoginSession> findById(String id);

    Optional<LoginSession> findByIdForUpdate(String id);

    void rotate(@Param("id") String id, @Param("hash") String hash, @Param("now") Instant now,
            @Param("idleUntil") Instant idleUntil);

    void revoke(@Param("id") String id, @Param("now") Instant now);

    void revokeByUser(@Param("userId") String userId, @Param("now") Instant now);

    int deleteExpired(Instant before);
}
