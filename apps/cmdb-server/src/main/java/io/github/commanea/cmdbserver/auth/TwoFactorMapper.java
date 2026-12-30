package io.github.commanea.cmdbserver.auth;

import java.time.Instant;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 2단계 인증의 SQL. */
@Mapper
interface TwoFactorMapper {

    /**
     * 저장된 설정.
     *
     * @param secretCipher 암호화한 비밀키
     * @param confirmed    코드를 확인해 켰는지 여부
     */
    record TwoFactor(String secretCipher, Boolean confirmed) {
    }

    Optional<TwoFactor> find(String userId);

    void insert(@Param("userId") String userId, @Param("cipher") String cipher, @Param("now") Instant now);

    void confirm(String userId);

    /** 이미 쓴 코드이면 바꾸지 않고 0을 돌려준다. */
    int useStep(@Param("userId") String userId, @Param("step") long step);

    int delete(String userId);

    void insertRecoveryCode(@Param("userId") String userId, @Param("hash") String hash);

    int deleteRecoveryCode(@Param("userId") String userId, @Param("hash") String hash);

    void deleteRecoveryCodes(String userId);

    int countRecoveryCodes(String userId);
}
