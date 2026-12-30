package io.github.commanea.cmdbserver.schema;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 클래스 API. */
@RestController
@RequestMapping("/api/v1/classes")
class ClassController {

    private final ClassService classService;

    ClassController(ClassService classService) {
        this.classService = classService;
    }

    /** 볼 수 있는 클래스를 물려받은 항목과 함께 조회한다. */
    @GetMapping
    List<ClassResponse> list() {
        return classService.list();
    }

    /** 클래스를 조회한다. */
    @GetMapping("/{code}")
    ClassResponse get(@PathVariable String code) {
        return classService.get(code);
    }

    /** 클래스를 만든다. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ClassResponse create(@Valid @RequestBody ClassRequest request) {
        return classService.create(request);
    }

    /** 클래스와 항목을 수정한다. */
    @PutMapping("/{code}")
    ClassResponse update(@PathVariable String code, @Valid @RequestBody ClassRequest request) {
        return classService.update(code, request);
    }

    /** 클래스를 삭제한다. 객체나 하위 클래스가 있으면 거부한다. */
    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String code, @RequestParam int version) {
        classService.delete(code, version);
    }
}
