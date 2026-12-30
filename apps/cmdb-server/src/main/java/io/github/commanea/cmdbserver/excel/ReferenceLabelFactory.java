package io.github.commanea.cmdbserver.excel;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.system.NavigationService;
import org.springframework.stereotype.Component;

/** 요청마다 새로 쓰는 {@link ReferenceLabels}를 만든다. */
@Component
class ReferenceLabelFactory {

    private final ExcelReferenceMapper mapper;
    private final AccessGuard accessGuard;
    private final NavigationService navigationService;

    ReferenceLabelFactory(ExcelReferenceMapper mapper, AccessGuard accessGuard,
            NavigationService navigationService) {
        this.mapper = mapper;
        this.accessGuard = accessGuard;
        this.navigationService = navigationService;
    }

    /**
     * 만든다.
     *
     * @param catalog 클래스 구성
     * @return 참조의 이름표
     */
    ReferenceLabels create(ClassCatalog catalog) {
        return new ReferenceLabels(mapper, catalog, accessGuard, navigationService::codes);
    }
}
