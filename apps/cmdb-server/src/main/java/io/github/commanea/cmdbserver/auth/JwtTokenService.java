package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.common.Ids;
import io.github.commanea.cmdbserver.common.database.DatabaseType;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/** 액세스 토큰을 만들고 검증한다. 권한은 토큰에 넣지 않고 요청마다 DB에서 확인한다. */
@Component
class JwtTokenService implements JwtDecoder {

    /** 로그인 세션 ID를 담는 항목. */
    static final String SESSION_CLAIM = "sid";

    private static final Logger log = LoggerFactory.getLogger(JwtTokenService.class);
    private static final String ISSUER = "cmdb-server";
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtEncoder encoder;
    private final NimbusJwtDecoder decoder;
    private final SecurityProperties properties;
    private final Clock clock;

    JwtTokenService(SecurityProperties properties, DatabaseType databaseType, Clock clock) {
        SecretKey key = new SecretKeySpec(secret(properties.jwtSecret(), databaseType), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        this.decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * 액세스 토큰을 만든다.
     *
     * @param userId    사용자 ID
     * @param sessionId 세션 ID
     * @return 서명한 토큰
     */
    String issue(String userId, String sessionId) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder().id(Ids.next()).issuer(ISSUER).subject(userId)
                .claim(SESSION_CLAIM, sessionId).issuedAt(now).expiresAt(now.plus(properties.accessTokenTtl()))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    @Override
    public Jwt decode(String token) {
        return decoder.decode(token);
    }

    private static byte[] secret(String configured, DatabaseType databaseType) {
        if (configured != null && !configured.isBlank()) {
            byte[] secret = configured.getBytes(StandardCharsets.UTF_8);
            if (secret.length < MIN_SECRET_BYTES) {
                throw new IllegalStateException("CMDB_JWT_SECRET은 32바이트 이상이어야 합니다.");
            }
            return secret;
        }
        if (databaseType != DatabaseType.H2) {
            throw new IllegalStateException("CMDB_JWT_SECRET에 32바이트 이상의 임의 문자열을 지정해 주세요.");
        }
        log.warn("CMDB_JWT_SECRET이 없어 임시 비밀키를 만들었습니다. 서버를 다시 시작하면 로그인이 풀립니다.");
        byte[] secret = new byte[MIN_SECRET_BYTES];
        new SecureRandom().nextBytes(secret);
        return secret;
    }
}
