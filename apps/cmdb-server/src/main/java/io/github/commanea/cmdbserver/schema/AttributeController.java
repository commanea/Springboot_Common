package io.github.commanea.cmdbserver.schema;

import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import jakarta.validation.Valid;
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

/** 속성 API. */
@RestController
@RequestMapping("/api/v1/attributes")
class AttributeController {

    private final AttributeService attributeService;

    AttributeController(AttributeService attributeService) {
        this.attributeService = attributeService;
    }

    /** 속성을 검색한다. */
    @GetMapping
    PageResponse<Attribute> search(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) DataType dataType, @Valid PageRequest page) {
        return attributeService.search(keyword, dataType, page);
    }

    /** 속성을 조회한다. */
    @GetMapping("/{id}")
    Attribute get(@PathVariable String id) {
        return attributeService.get(id);
    }

    /** 속성을 만든다. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Attribute create(@Valid @RequestBody AttributeRequest request) {
        return attributeService.create(request);
    }

    /** 속성을 수정한다. 코드와 자료형은 바꿀 수 없다. */
    @PutMapping("/{id}")
    Attribute update(@PathVariable String id, @Valid @RequestBody AttributeRequest request) {
        return attributeService.update(id, request);
    }

    /** 속성을 삭제한다. 클래스에서 쓰면 거부한다. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, @RequestParam int version) {
        attributeService.delete(id, version);
    }
}
