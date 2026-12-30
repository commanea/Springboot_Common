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

    @GetMapping
    PageResponse<Attribute> search(@RequestParam(required = false) String keyword,
            @RequestParam(required = false) DataType dataType, @Valid PageRequest page) {
        return attributeService.search(keyword, dataType, page);
    }

    @GetMapping("/{id}")
    Attribute get(@PathVariable String id) {
        return attributeService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    Attribute create(@Valid @RequestBody AttributeRequest request) {
        return attributeService.create(request);
    }

    @PutMapping("/{id}")
    Attribute update(@PathVariable String id, @Valid @RequestBody AttributeRequest request) {
        return attributeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String id, @RequestParam int version) {
        attributeService.delete(id, version);
    }
}
