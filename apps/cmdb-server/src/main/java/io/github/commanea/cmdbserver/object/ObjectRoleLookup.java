package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.access.RoleLookup;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import org.springframework.stereotype.Component;

/** 객체의 클래스로 역할인지 확인한다. */
@Component
class ObjectRoleLookup implements RoleLookup {

    private final CiObjectMapper objectMapper;
    private final ClassCatalogLoader catalogLoader;

    ObjectRoleLookup(CiObjectMapper objectMapper, ClassCatalogLoader catalogLoader) {
        this.objectMapper = objectMapper;
        this.catalogLoader = catalogLoader;
    }

    @Override
    public boolean isRole(String objectId) {
        return objectMapper.findById(objectId)
                .filter(row -> catalogLoader.load().byId(row.classId()).code().equals("Role")).isPresent();
    }
}
