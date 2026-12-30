package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.CurrentUser;
import java.util.List;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/** 검증한 토큰을 지금의 사용자로 바꾼다. 로그아웃과 권한 변경이 다음 요청부터 바로 적용된다. */
@Component
class CurrentUserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final AuthenticationService authenticationService;

    CurrentUserAuthenticationConverter(AuthenticationService authenticationService) {
        this.authenticationService = authenticationService;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        CurrentUser user = authenticationService
                .loadCurrentUser(jwt.getSubject(), jwt.getClaimAsString(JwtTokenService.SESSION_CLAIM))
                .orElseThrow(() -> new InvalidBearerTokenException("Session is no longer active"));
        return UsernamePasswordAuthenticationToken.authenticated(user, null, List.of());
    }
}
