package io.github.commanea.cmdbserver.graph;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.graph.GraphMapper.Link;
import io.github.commanea.cmdbserver.graph.GraphView.Edge;
import io.github.commanea.cmdbserver.graph.GraphView.Node;
import io.github.commanea.cmdbserver.object.FieldGuard;
import io.github.commanea.cmdbserver.object.ObjectService;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 객체를 가운데 두고 연결된 객체를 단계별로 넓혀 간다. */
@Service
public class GraphService {

    private static final int MAX_DEPTH = 3;
    private static final int MAX_NODES = 100;
    private static final int MAX_LINKS = 300;
    /** 거의 모든 객체가 가리켜 관계를 보는 데 도움이 되지 않는 클래스. */
    private static final String CODE = "Code";

    private final GraphMapper graphMapper;
    private final ObjectService objectService;
    private final ClassCatalogLoader catalogLoader;
    private final AccessGuard accessGuard;
    private final FieldGuard fieldGuard;

    GraphService(GraphMapper graphMapper, ObjectService objectService, ClassCatalogLoader catalogLoader,
            AccessGuard accessGuard, FieldGuard fieldGuard) {
        this.graphMapper = graphMapper;
        this.objectService = objectService;
        this.catalogLoader = catalogLoader;
        this.accessGuard = accessGuard;
        this.fieldGuard = fieldGuard;
    }

    /**
     * 관계도를 만든다. 볼 수 있는 클래스의 객체만 담는다.
     *
     * @param id    가운데 객체의 ID
     * @param depth 넓혀 갈 단계. 1부터 3까지
     * @return 관계도
     */
    @Transactional(readOnly = true)
    public GraphView graph(String id, int depth) {
        ObjectView root = objectService.get(id);
        ClassCatalog catalog = catalogLoader.load();
        List<String> classIds = catalog.all().stream()
                .filter(ciClass -> !ciClass.code().equals(CODE) && accessGuard.can(ciClass, Action.READ))
                .map(CiClass::id).toList();
        Set<String> hiddenFieldIds = fieldGuard.hiddenFieldIds();
        Map<String, Node> nodes = new LinkedHashMap<>();
        nodes.put(id, node(catalog.require(root.classCode()), id, root.name(), 0));
        Set<Edge> edges = new LinkedHashSet<>();
        List<String> frontier = List.of(id);
        boolean truncated = false;
        int limit = Math.max(1, Math.min(depth, MAX_DEPTH));
        for (int step = 1; step <= limit && !frontier.isEmpty() && !classIds.isEmpty(); step++) {
            List<String> next = new ArrayList<>();
            for (boolean outgoing : new boolean[] {true, false}) {
                List<Link> links = graphMapper.findLinks(frontier, classIds, hiddenFieldIds, outgoing, MAX_LINKS + 1);
                truncated |= links.size() > MAX_LINKS;
                for (Link link : links.subList(0, Math.min(links.size(), MAX_LINKS))) {
                    Node other = outgoing ? node(catalog.byId(link.toClassId()), link.toId(), link.toName(), step)
                            : node(catalog.byId(link.fromClassId()), link.fromId(), link.fromName(), step);
                    if (!nodes.containsKey(other.id())) {
                        if (nodes.size() >= MAX_NODES) {
                            truncated = true;
                            continue;
                        }
                        nodes.put(other.id(), other);
                        // 사용자나 부서에는 관계없는 객체까지 모이므로 더 넓히지 않는다.
                        if (!catalog.require(other.classCode()).system()) {
                            next.add(other.id());
                        }
                    }
                    edges.add(new Edge(link.fromId(), link.toId(), link.fieldName()));
                }
            }
            frontier = next;
        }
        return new GraphView(List.copyOf(nodes.values()), List.copyOf(edges), truncated);
    }

    private static Node node(CiClass ciClass, String id, String name, int depth) {
        return new Node(id, name, ciClass.code(), ciClass.name(), ciClass.icon(), depth);
    }
}
