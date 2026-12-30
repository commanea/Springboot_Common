package io.github.commanea.cmdbserver.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 본인의 2단계 인증 API. */
@RestController
@RequestMapping("/api/v1/me/two-factor")
class TwoFactorController {

    private final TwoFactorService twoFactorService;

    TwoFactorController(TwoFactorService twoFactorService) {
        this.twoFactorService = twoFactorService;
    }

    /**
     * 설정을 시작하는 요청.
     *
     * @param password 지금 비밀번호
     */
    record PrepareRequest(@NotBlank @Size(max = 200) String password) {

        /** 로그에 비밀번호가 남지 않게 한다. */
        @Override
        public String toString() {
            return "PrepareRequest";
        }
    }

    /**
     * 켜는 요청.
     *
     * @param code 인증 앱의 코드
     */
    record ConfirmRequest(@NotBlank @Size(max = 50) String code) {
    }

    /**
     * 끄는 요청.
     *
     * @param password 지금 비밀번호
     * @param code     인증 앱의 코드나 복구 코드
     */
    record DisableRequest(@NotBlank @Size(max = 200) String password, @NotBlank @Size(max = 50) String code) {

        /** 로그에 비밀번호가 남지 않게 한다. */
        @Override
        public String toString() {
            return "DisableRequest";
        }
    }

    /**
     * 켠 결과.
     *
     * @param recoveryCodes 한 번만 보여 줄 복구 코드
     */
    record ConfirmResponse(List<String> recoveryCodes) {
    }

    /** 설정 상태를 조회한다. */
    @GetMapping
    TwoFactorService.Status status() {
        return twoFactorService.status();
    }

    /** 인증 앱에 넣을 비밀키를 만든다. 코드를 확인하기 전에는 켜지지 않는다. */
    @PostMapping
    TwoFactorService.Setup prepare(@Valid @RequestBody PrepareRequest request) {
        return twoFactorService.prepare(request.password());
    }

    /** 인증 앱의 코드를 확인하고 켠다. */
    @PostMapping("/confirm")
    ConfirmResponse confirm(@Valid @RequestBody ConfirmRequest request) {
        return new ConfirmResponse(twoFactorService.confirm(request.code()));
    }

    /** 끈다. */
    @PostMapping("/disable")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void disable(@Valid @RequestBody DisableRequest request) {
        twoFactorService.disable(request.password(), request.code());
    }
}
