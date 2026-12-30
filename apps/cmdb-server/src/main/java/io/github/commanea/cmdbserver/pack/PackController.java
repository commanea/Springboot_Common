package io.github.commanea.cmdbserver.pack;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 기본 구성 API. */
@RestController
@RequestMapping("/api/v1/packs")
class PackController {

    private final PackService packService;

    PackController(PackService packService) {
        this.packService = packService;
    }

    /** 설치할 수 있는 기본 구성을 조회한다. */
    @GetMapping
    List<PackView> list() {
        return packService.list();
    }

    /** 기본 구성을 설치한다. */
    @PostMapping("/{code}/install")
    PackView install(@PathVariable String code) {
        return packService.install(code);
    }
}
