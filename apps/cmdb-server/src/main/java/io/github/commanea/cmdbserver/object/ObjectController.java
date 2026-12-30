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
    private final ReadAuditor readAuditor;

    ObjectController(ObjectService objectService, ReadAuditor readAuditor) {
        this.objectService = objectService;
        this.readAuditor = readAuditor;
    }

    /** 값에 쉼표가 있어도 나뉘지 않도록 {@code filter}는 변환하지 않은 파라미터에서 꺼낸다. */
    @GetMapping("/classes/{classCode}/objects")
    PageResponse<ObjectView> search(@PathVariable String classCode, @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String sort, @RequestParam MultiValueMap<String, String> parameters,
            @Valid PageRequest page) {
        List<String> filters = parameters.getOrDefault("filter", List.of());
        PageResponse<ObjectView> found = objectService.search(classCode, keyword, filters, sort, page);
        readAuditor.listed(found.items());
        return found;
    }

    /** 클래스의 객체를 나누지 않고 모두 조회한다. 코드나 부서처럼 적은 데이터에 쓴다. */
    @GetMapping("/classes/{classCode}/objects/all")
    List<ObjectView> all(@PathVariable String classCode, @RequestParam(required = false) String sort,
            @RequestParam MultiValueMap<String, String> parameters) {
        List<ObjectView> found = objectService.all(classCode, parameters.getOrDefault("filter", List.of()), sort);
        readAuditor.listed(found);
        return found;
    }

    /** 객체를 등록한다. */
    @PostMapping("/classes/{classCode}/objects")
    @ResponseStatus(HttpStatus.CREATED)
    ObjectView create(@PathVariable String classCode, @Valid @RequestBody ObjectRequest request) {
        return objectService.create(classCode, request.values());
    }

    /** 객체를 조회한다. */
    @GetMapping("/objects/{id}")
    ObjectView get(@PathVariable String id) {
        return readAuditor.viewed(objectService.get(id));
    }

    /** 여러 객체를 한 번에 수정한다. 하나라도 실패하면 모두 되돌린다. */
    @PutMapping("/objects")
    List<ObjectView> updateAll(@Valid @RequestBody BulkUpdateRequest request) {
        return objectService.updateAll(request);
    }

    /** 객체를 수정한다. 보내지 않은 항목은 그대로 두고 {@code null}은 지운다. */
    @PutMapping("/objects/{id}")
    ObjectView update(@PathVariable String id, @Valid @RequestBody ObjectRequest request) {
        return objectService.update(id, request);
    }

    /** 객체를 삭제한다. 다른 객체가 참조하면 거부한다. */
    @DeleteMapping("/objects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, @RequestParam int version) {
        objectService.delete(id, version);
    }

    /** 객체의 변경 이력을 조회한다. */
    @GetMapping("/objects/{id}/history")
    PageResponse<ObjectHistory> history(@PathVariable String id, @Valid PageRequest page) {
        return objectService.history(id, page);
    }

    /** 삭제한 객체를 최근 것부터 조회한다. */
    @GetMapping("/classes/{classCode}/deleted")
    PageResponse<DeletedObject> deleted(@PathVariable String classCode, @Valid PageRequest page) {
        return objectService.deleted(classCode, page);
    }

    /** 삭제한 객체를 같은 ID로 되살린다. */
    @PostMapping("/objects/{id}/restore")
    RestoreResult restore(@PathVariable String id) {
        return objectService.restore(id);
    }

    /** 이 객체를 참조하는 객체를 조회한다. */
    @GetMapping("/objects/{id}/references")
    PageResponse<ObjectReference> references(@PathVariable String id, @Valid PageRequest page) {
        return objectService.references(id, page);
    }
}
