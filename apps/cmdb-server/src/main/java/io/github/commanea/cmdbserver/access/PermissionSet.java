package io.github.commanea.cmdbserver.access;

import io.github.commanea.cmdbserver.schema.CiClass;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;

/**
 * 한 사용자가 여러 역할에서 받은 권한을 합친 것.
 *
 * @param grants 허용된 자원과 동작
 */
public record PermissionSet(Set<Grant> grants) {

    /**
     * 바뀌지 않는 사본을 만든다.
     *
     * @param grants 허용된 자원과 동작
     */
    public PermissionSet {
        grants = Set.copyOf(grants);
    }

    /**
     * 모든 권한이 있는지 확인한다.
     *
     * @return 관리자이면 {@code true}
     */
    public boolean isAdministrator() {
        return grants.stream().anyMatch(grant -> grant.resource().equals(Resources.ALL));
    }

    /**
     * 자원에 동작을 할 수 있는지 확인한다. 클래스의 객체는 {@link #allows(CiClass, Action)}를 쓴다.
     *
     * @param resource 자원 이름
     * @param action   동작
     * @return 할 수 있으면 {@code true}
     */
    public boolean allows(String resource, Action action) {
        return isAdministrator() || grants.contains(new Grant(resource, action));
    }

    /**
     * 클래스의 객체에 동작을 할 수 있는지 확인한다. 전체 클래스 권한으로는 시스템 클래스를 바꾸지 못한다.
     *
     * @param ciClass 클래스
     * @param action  동작
     * @return 할 수 있으면 {@code true}
     */
    public boolean allows(CiClass ciClass, Action action) {
        boolean direct = allows(Resources.ofClass(ciClass.code()), action);
        Optional<String> dedicated = Resources.dedicated(ciClass.code());
        if (dedicated.isPresent()) {
            return allows(dedicated.get(), action) || direct && action == Action.READ;
        }
        return direct || (action == Action.READ || !ciClass.system()) && allows(Resources.ALL_CLASSES, action);
    }

    /**
     * 다른 권한을 모두 포함하는지 확인한다. 자기보다 큰 권한을 다루지 못하게 할 때 쓴다.
     *
     * @param others 비교할 권한
     * @return 모두 가지고 있으면 {@code true}
     */
    public boolean covers(Collection<Grant> others) {
        return isAdministrator() || grants.containsAll(others);
    }
}
