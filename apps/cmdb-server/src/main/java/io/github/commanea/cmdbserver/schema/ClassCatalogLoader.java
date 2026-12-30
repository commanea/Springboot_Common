package io.github.commanea.cmdbserver.schema;

import org.springframework.stereotype.Component;

/** DB에서 {@link ClassCatalog}를 읽는다. 서버가 여러 대여도 어긋나지 않도록 저장해 두지 않는다. */
@Component
public class ClassCatalogLoader {

    private final ClassMapper classMapper;

    ClassCatalogLoader(ClassMapper classMapper) {
        this.classMapper = classMapper;
    }

    /**
     * 지금의 클래스와 항목을 읽는다.
     *
     * @return 모든 클래스와 항목
     */
    public ClassCatalog load() {
        return new ClassCatalog(classMapper.findAll(), classMapper.findAllFields());
    }
}
