package io.github.commanea.cmdbserver.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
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

    @GetMapping("/api/v1/users/{id}/account")
    AccountStatus status(@PathVariable String id) {
        return userAccountService.status(id);
    }

    @PostMapping("/api/v1/users/{id}/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlock(@PathVariable String id) {
        userAccountService.unlock(id);
    }

    @PostMapping("/api/v1/users/{id}/password-reset")
    PasswordResetResponse resetPassword(@PathVariable String id) {
        return new PasswordResetResponse(userAccountService.resetPassword(id));
    }
}
