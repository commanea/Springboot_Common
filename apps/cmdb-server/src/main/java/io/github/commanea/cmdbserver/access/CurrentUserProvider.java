package io.github.commanea.cmdbserver.access;

import java.util.Optional;

/** 요청을 보낸 사용자를 알려 준다. */
public interface CurrentUserProvider {

    /**
     * 로그인한 사용자를 찾는다.
     *
     * @return 사용자. 로그인하지 않았으면 비어 있다
     */
    Optional<CurrentUser> find();

    /**
     * 로그인한 사용자를 돌려준다.
     *
     * @return 사용자
     * @throws io.github.commanea.cmdbserver.common.error.ApiException 로그인하지 않은 경우
     */
    CurrentUser require();
}
