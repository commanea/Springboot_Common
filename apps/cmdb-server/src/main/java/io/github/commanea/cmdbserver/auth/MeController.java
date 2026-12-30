package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.access.Grant;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 본인 정보 API. */
@RestController
@RequestMapping("/api/v1/me")
class MeController {

    private final CurrentUserProvider currentUserProvider;
    private final PasswordService passwordService;

    MeController(CurrentUserProvider currentUserProvider, PasswordService passwordService) {
        this.currentUserProvider = currentUserProvider;
        this.passwordService = passwordService;
    }

    /**
     * 본인 정보.
     *
     * @param id                 사용자 ID
     * @param loginId            로그인 ID
     * @param name               이름
     * @param mustChangePassword 비밀번호를 바꿔야 하는지 여부
     * @param mustSetUpTwoFactor 2단계 인증을 켜야 하는지 여부
     * @param administrator      관리자 여부
     * @param grants             권한. 화면에서 버튼을 숨기는 데만 쓴다
     */
    record MeResponse(String id, String loginId, String name, boolean mustChangePassword, boolean mustSetUpTwoFactor,
            boolean administrator, Set<Grant> grants) {
    }

    /**
     * 비밀번호 변경 요청.
     *
     * @param currentPassword 지금 비밀번호
     * @param newPassword     새 비밀번호
     */
    record PasswordChangeRequest(@NotBlank @Size(max = 200) String currentPassword,
            @NotBlank @Size(max = 200) String newPassword) {

        /** 로그에 비밀번호가 남지 않게 한다. */
        @Override
        public String toString() {
            return "PasswordChangeRequest";
        }
    }

    /** 본인의 정보와 권한을 조회한다. */
    @GetMapping
    MeResponse me() {
        CurrentUser user = currentUserProvider.require();
        return new MeResponse(user.id(), user.loginId(), user.name(), user.mustChangePassword(),
                user.mustSetUpTwoFactor(),
                user.permissions().isAdministrator(), user.permissions().grants());
    }

    /** 비밀번호를 바꾸고 모든 세션을 끊는다. */
    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@Valid @RequestBody PasswordChangeRequest request) {
        passwordService.change(request.currentPassword(), request.newPassword());
    }
}
