package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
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

/** 객체 API. */
@RestController
@RequestMapping("/api/v1")
class ObjectController {

    private final ObjectService objectService;

    ObjectController(ObjectService objectService) {
        this.objectService = objectService;
    }

    /** 값에 쉼표가 있어도 나뉘지 않도록 {@code filter}는 변환하지 않은 파라미터에서 꺼낸다. */
    @GetMapping("/classes/{classCode}/objects")
    PageResponse<ObjectView> search(@PathVariable String classCode, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sort, @RequestParam MultiValueMap<String, String> parameters,
            @Valid PageRequest page) {
        List<String> filters = parameters.getOrDefault("filter", List.of());
        return objectService.search(classCode, keyword, filters, sort, page);
    }

    @GetMapping("/classes/{classCode}/objects/all")
    List<ObjectView> all(@PathVariable String classCode, @RequestParam(required = false) String sort,
            @RequestParam MultiValueMap<String, String> parameters) {
        return objectService.all(classCode, parameters.getOrDefault("filter", List.of()), sort);
    }

    @PostMapping("/classes/{classCode}/objects")
    @ResponseStatus(HttpStatus.CREATED)
    ObjectView create(@PathVariable String classCode, @Valid @RequestBody ObjectRequest request) {
        return objectService.create(classCode, request.values());
    }

    @GetMapping("/objects/{id}")
    ObjectView get(@PathVariable String id) {
        return objectService.get(id);
    }

    @PutMapping("/objects")
    List<ObjectView> updateAll(@Valid @RequestBody BulkUpdateRequest request) {
        return objectService.updateAll(request);
    }

    @PutMapping("/objects/{id}")
    ObjectView update(@PathVariable String id, @Valid @RequestBody ObjectRequest request) {
        return objectService.update(id, request);
    }

    @DeleteMapping("/objects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, @RequestParam int version) {
        objectService.delete(id, version);
    }

    @GetMapping("/objects/{id}/history")
    PageResponse<ObjectHistory> history(@PathVariable String id, @Valid PageRequest page) {
        return objectService.history(id, page);
    }

    @GetMapping("/objects/{id}/references")
    PageResponse<ObjectReference> references(@PathVariable String id, @Valid PageRequest page) {
        return objectService.references(id, page);
    }
}
