package io.github.commanea.cmdbserver.auth;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/** 사용자 계정 API. 사용자의 정보는 객체 API로 다룬다. */
@RestController
class UserAccountController {

    private final UserAccountService userAccountService;

    UserAccountController(UserAccountService userAccountService) {
        this.userAccountService = userAccountService;
    }

    /**
     * 발급한 임시 비밀번호.
     *
     * @param temporaryPassword 임시 비밀번호
     */
    record PasswordResetResponse(String temporaryPassword) {
    }

    @PostMapping("/api/v1/users/{id}/password-reset")
    PasswordResetResponse resetPassword(@PathVariable String id) {
        return new PasswordResetResponse(userAccountService.resetPassword(id));
    }
}
