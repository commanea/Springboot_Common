package io.github.commanea.cmdbserver.auth;

import java.time.Instant;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 한 번만 쓰는 토큰의 SQL. */
@Mapper
interface OneTimeTokenMapper {

    void insert(@Param("hash") String hash, @Param("userId") String userId,
            @Param("purpose") OneTimeTokens.Purpose purpose,
            @Param("now") Instant now, @Param("expiresAt") Instant expiresAt);

    /** 같은 토큰을 동시에 두 번 쓰지 못하도록 행을 잠근다. */
    Optional<String> findUserIdForUpdate(@Param("hash") String hash, @Param("purpose") OneTimeTokens.Purpose purpose,
            @Param("now") Instant now);

    int countSince(@Param("userId") String userId, @Param("purpose") OneTimeTokens.Purpose purpose,
            @Param("since") Instant since);

    void delete(String hash);

    void deleteByUser(@Param("userId") String userId, @Param("purpose") OneTimeTokens.Purpose purpose);

    void deleteExpired(Instant now);
}
