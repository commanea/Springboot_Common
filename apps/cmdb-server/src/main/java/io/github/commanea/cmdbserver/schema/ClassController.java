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

    @GetMapping
    List<ClassResponse> list() {
        return classService.list();
    }

    @GetMapping("/{code}")
    ClassResponse get(@PathVariable String code) {
        return classService.get(code);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ClassResponse create(@Valid @RequestBody ClassRequest request) {
        return classService.create(request);
    }

    @PutMapping("/{code}")
    ClassResponse update(@PathVariable String code, @Valid @RequestBody ClassRequest request) {
        return classService.update(code, request);
    }

    @DeleteMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String code, @RequestParam int version) {
        classService.delete(code, version);
    }
}
