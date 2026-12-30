package io.github.commanea.cmdbserver.access;

import io.github.commanea.cmdbserver.common.error.ApiException;
import org.springframework.stereotype.Component;

/** 로그인할 수 있는 관리자가 한 명도 남지 않는 일을 막는다. */
@Component
public class AdministratorGuard {

    private final GrantMapper grantMapper;

    /**
     * 만든다.
     *
     * @param grantMapper 권한 SQL
     */
    public AdministratorGuard(GrantMapper grantMapper) {
        this.grantMapper = grantMapper;
    }

    /** 사용자나 역할을 바꾸기 전에 부른다. 동시에 바꾸는 작업을 기다리게 한다. */
    public void lock() {
        grantMapper.lockSystem();
    }

    /** 사용자나 역할을 바꾼 뒤에 부른다. 관리자가 없으면 오류를 내어 변경을 되돌린다. */
    public void verify() {
        if (grantMapper.countActiveAdministrators() == 0) {
            throw ApiException.conflict("로그인할 수 있는 관리자가 한 명 이상 있어야 합니다.");
        }
    }
}
