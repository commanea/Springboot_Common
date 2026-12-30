package io.github.commanea.cmdbserver.graph;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 관계도 API. */
@RestController
class GraphController {

    private final GraphService graphService;

    GraphController(GraphService graphService) {
        this.graphService = graphService;
    }

    /** 객체의 관계도를 조회한다. 단계는 1부터 3까지이다. */
    @GetMapping("/api/v1/objects/{id}/graph")
    GraphView graph(@PathVariable String id, @RequestParam(defaultValue = "1") int depth) {
        return graphService.graph(id, depth);
    }
}
