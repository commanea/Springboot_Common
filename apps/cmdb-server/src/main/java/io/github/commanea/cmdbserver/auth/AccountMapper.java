package io.github.commanea.cmdbserver.auth;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 계정과 비밀번호의 SQL. */
@Mapper
interface AccountMapper {

    Optional<String> findUserIdByLoginHash(String hash);

    Optional<Account> findAccount(String userId);

    void insertCredential(@Param("userId") String userId, @Param("hash") String hash,
            @Param("mustChange") boolean mustChange, @Param("now") Instant now);

    int updatePassword(@Param("userId") String userId, @Param("hash") String hash,
            @Param("mustChange") boolean mustChange, @Param("now") Instant now);

    void increaseFailure(String userId);

    int lockWhenExceeded(@Param("userId") String userId, @Param("limit") int limit, @Param("until") Instant until);

    void recordSuccess(@Param("userId") String userId, @Param("now") Instant now);

    void unlock(String userId);

    void insertPasswordHistory(@Param("id") String id, @Param("userId") String userId, @Param("hash") String hash,
            @Param("now") Instant now);

    List<String> findRecentPasswords(@Param("userId") String userId, @Param("size") int size);

    /**
     * 사용자의 이메일을 찾는다.
     *
     * @param userId 사용자 ID
     * @return 이메일. 적지 않았으면 비어 있다
     */
    Optional<String> findEmail(String userId);
}
