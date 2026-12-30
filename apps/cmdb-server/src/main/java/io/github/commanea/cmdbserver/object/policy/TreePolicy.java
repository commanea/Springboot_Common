package io.github.commanea.cmdbserver.object.policy;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.List;
import org.springframework.stereotype.Component;

/** 부서나 메뉴처럼 {@code parent} 항목으로 만든 계층이 순환하지 않게 한다. */
@Component
class TreePolicy implements ObjectPolicy {

    private static final String PARENT = "parent";
    private static final int MAX_DEPTH = 50;

    private final ReferenceReader referenceReader;

    TreePolicy(ReferenceReader referenceReader) {
        this.referenceReader = referenceReader;
    }

    @Override
    public boolean supports(ObjectChange change) {
        return change.after().containsKey(PARENT) && change.catalog().fields(change.ciClass()).stream()
                .filter(field -> field.code().equals(PARENT)).map(ClassField::refClassCode)
                .anyMatch(target -> target != null && change.catalog().isA(change.ciClass(), target));
    }

    @Override
    public void before(ObjectChange change) {
        List<String> parents = ObjectChange.references(change.after(), PARENT);
        for (int depth = 0; !parents.isEmpty(); depth++) {
            if (depth >= MAX_DEPTH || parents.contains(change.objectId())) {
                throw ApiException.invalid(PARENT, "자신이나 하위 항목을 상위로 고를 수 없습니다.");
            }
            parents = parents.stream().flatMap(id -> referenceReader.references(id, PARENT).stream()).toList();
        }
    }
}
