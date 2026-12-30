package io.github.commanea.cmdbserver.access;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.Collection;
import org.springframework.stereotype.Component;

/** 요청한 사용자의 권한을 확인한다. 권한이 없으면 {@link ErrorCode#FORBIDDEN} 오류를 낸다. */
@Component
public class AccessGuard {

    private final CurrentUserProvider currentUserProvider;

    /**
     * 만든다.
     *
     * @param currentUserProvider 요청한 사용자를 알려 주는 객체
     */
    public AccessGuard(CurrentUserProvider currentUserProvider) {
        this.currentUserProvider = currentUserProvider;
    }

    /**
     * 자원의 권한을 확인한다.
     *
     * @param resource 자원 이름
     * @param action   동작
     */
    public void require(String resource, Action action) {
        check(currentUserProvider.require().permissions().allows(resource, action));
    }

    /**
     * 클래스에 속한 객체의 권한을 확인한다.
     *
     * @param ciClass 클래스
     * @param action  동작
     */
    public void require(CiClass ciClass, Action action) {
        check(can(ciClass, action));
    }

    /**
     * 클래스에 속한 객체의 권한이 있는지 알려 준다.
     *
     * @param ciClass 클래스
     * @param action  동작
     * @return 권한이 있으면 {@code true}
     */
    public boolean can(CiClass ciClass, Action action) {
        return currentUserProvider.require().permissions().allows(ciClass, action);
    }

    /**
     * 항목의 값을 보거나 고칠 권한이 있는지 알려 준다. 클래스 권한은 따로 확인한다.
     *
     * @param field  항목
     * @param action 조회나 수정
     * @return 권한이 있으면 {@code true}
     */
    public boolean can(ClassField field, Action action) {
        return currentUserProvider.require().permissions().allows(field, action);
    }

    /**
     * 다루려는 권한을 사용자가 모두 가지고 있는지 확인한다.
     *
     * @param grants 다루려는 권한
     */
    public void requireCovering(Collection<Grant> grants) {
        if (!currentUserProvider.require().permissions().covers(grants)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "자신보다 권한이 많은 사용자나 역할은 다룰 수 없습니다.");
        }
    }

    private static void check(boolean allowed) {
        if (!allowed) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }
}
