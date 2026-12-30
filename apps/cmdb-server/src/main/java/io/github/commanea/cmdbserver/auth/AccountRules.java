package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.PermissionSet;
import io.github.commanea.cmdbserver.access.Resources;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

/** 계정을 쓸 수 있는 조건. 기간과 주소는 설정으로 켠다. */
@Component
class AccountRules {

    /** 이 자원의 권한이 하나라도 있으면 관리자로 본다. */
    private static final Set<String> ADMINISTRATIVE =
            Set.of(Resources.ALL, Resources.SECURITY, Resources.SCHEMA, Resources.AUDIT);

    private final int passwordMaxDays;
    private final int dormantDays;
    private final List<IpAddressMatcher> administratorAddresses;

    AccountRules(SecurityProperties properties) {
        this.passwordMaxDays = properties.passwordMaxDays();
        this.dormantDays = properties.dormantDays();
        this.administratorAddresses = properties.adminAllowedIps().stream().filter(address -> !address.isBlank())
                .map(address -> new IpAddressMatcher(address.strip())).toList();
    }

    /**
     * 로그인할 수 있는 계정인지 확인한다.
     *
     * @param account 계정
     * @param now     지금
     * @return 쓸 수 있으면 {@code true}
     */
    boolean isUsable(Account account, Instant now) {
        return account.isUsable(now) && !isDormant(account, now);
    }

    /**
     * 오래 쓰지 않아 멈춘 계정인지 확인한다. 비밀번호를 새로 발급하면 풀린다.
     *
     * @param account 계정
     * @param now     지금
     * @return 멈췄으면 {@code true}
     */
    boolean isDormant(Account account, Instant now) {
        return account.lastUsedAt() != null && isOver(account.lastUsedAt(), dormantDays, now);
    }

    /**
     * 비밀번호를 바꿔야 하는지 확인한다.
     *
     * @param account 계정
     * @param now     지금
     * @return 임시 비밀번호이거나 기간이 지났으면 {@code true}
     */
    boolean mustChangePassword(Account account, Instant now) {
        return Boolean.TRUE.equals(account.mustChangePassword()) || isOver(account.changedAt(), passwordMaxDays, now);
    }

    /**
     * 관리자가 허용한 주소에서 접속했는지 확인한다. 관리자가 아니거나 주소를 정하지 않았으면 제한하지 않는다.
     *
     * @param permissions 권한
     * @param clientIp    접속 주소
     * @return 허용하면 {@code true}
     */
    boolean isAddressAllowed(PermissionSet permissions, String clientIp) {
        return administratorAddresses.isEmpty()
                || permissions.grants().stream().noneMatch(grant -> ADMINISTRATIVE.contains(grant.resource()))
                || administratorAddresses.stream().anyMatch(address -> address.matches(clientIp));
    }

    private static boolean isOver(Instant from, int days, Instant now) {
        return days > 0 && from.plus(Duration.ofDays(days)).isBefore(now);
    }
}
