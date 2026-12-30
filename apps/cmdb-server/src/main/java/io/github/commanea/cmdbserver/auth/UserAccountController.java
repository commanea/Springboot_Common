package io.github.commanea.cmdbserver.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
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

    /** 계정의 잠금과 마지막 로그인 시각을 조회한다. */
    @GetMapping("/api/v1/users/{id}/account")
    AccountStatus status(@PathVariable String id) {
        return userAccountService.status(id);
    }

    /** 잠긴 계정을 푼다. */
    @PostMapping("/api/v1/users/{id}/unlock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlock(@PathVariable String id) {
        userAccountService.unlock(id);
    }

    /** 휴대전화를 잃어버린 사용자의 2단계 인증을 푼다. */
    @DeleteMapping("/api/v1/users/{id}/two-factor")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeTwoFactor(@PathVariable String id) {
        userAccountService.removeTwoFactor(id);
    }

    /** 임시 비밀번호를 발급하고 그 사용자의 세션을 모두 끊는다. */
    @PostMapping("/api/v1/users/{id}/password-reset")
    PasswordResetResponse resetPassword(@PathVariable String id) {
        return new PasswordResetResponse(userAccountService.resetPassword(id));
    }
}
