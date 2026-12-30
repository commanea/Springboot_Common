package io.github.commanea.cmdbserver.pack;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** 실행할 때 {@code packs} 폴더의 기본 구성을 모두 읽는다. 형식이 틀린 파일이 있으면 실행을 멈춘다. */
@Component
class PackLoader {

    private static final String LOCATION = "classpath*:packs/*.json";

    private final List<PackDefinition> packs;

    PackLoader(JsonMapper jsonMapper) throws IOException {
        List<PackDefinition> loaded = new ArrayList<>();
        for (Resource resource : new PathMatchingResourcePatternResolver().getResources(LOCATION)) {
            try (InputStream content = resource.getInputStream()) {
                loaded.add(jsonMapper.readValue(content, PackDefinition.class));
            }
        }
        loaded.sort(Comparator.comparing(PackDefinition::code));
        packs = List.copyOf(loaded);
    }

    /**
     * 모든 기본 구성을 돌려준다.
     *
     * @return 기본 구성
     */
    List<PackDefinition> packs() {
        return packs;
    }
}
