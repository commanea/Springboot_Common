package io.github.commanea.cmdbserver.access;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 역할의 권한 API. 역할 자체는 객체 API로 다룬다. */
@RestController
@RequestMapping("/api/v1/roles/{roleId}/grants")
class GrantController {

    private final GrantService grantService;

    GrantController(GrantService grantService) {
        this.grantService = grantService;
    }

    /**
     * 역할의 권한.
     *
     * @param grants 권한
     */
    record GrantList(@NotNull @Size(max = 2000) List<@Valid @NotNull Grant> grants) {
    }

    /** 역할의 권한을 조회한다. */
    @GetMapping
    GrantList get(@PathVariable String roleId) {
        return new GrantList(grantService.get(roleId));
    }

    /** 역할의 권한을 모두 바꾼다. 자기가 가진 권한만 줄 수 있다. */
    @PutMapping
    GrantList replace(@PathVariable String roleId, @Valid @RequestBody GrantList request) {
        return new GrantList(grantService.replace(roleId, request.grants()));
    }
}
