package io.github.commanea.cmdbserver.auth;

import java.time.Instant;
import java.util.List;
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

    void revokeOthers(@Param("userId") String userId, @Param("keepId") String keepId, @Param("now") Instant now);

    List<SessionView> findActive(@Param("userId") String userId, @Param("keyword") String keyword,
            @Param("now") Instant now, @Param("offset") int offset, @Param("size") int size);

    long countActive(@Param("userId") String userId, @Param("keyword") String keyword, @Param("now") Instant now);

    int deleteExpired(Instant before);
}
