package io.github.commanea.cmdbserver.system;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.object.ChangeType;
import io.github.commanea.cmdbserver.object.policy.ObjectChange;
import io.github.commanea.cmdbserver.object.policy.ObjectPolicy;
import io.github.commanea.cmdbserver.schema.AttributeService;
import org.springframework.stereotype.Component;

/** 속성이 쓰는 코드 그룹의 코드를 바꾸거나 지우지 못하게 한다. */
@Component
class CodeGroupPolicy implements ObjectPolicy {

    private static final String GROUP_CODE = "groupCode";

    private final AttributeService attributeService;

    CodeGroupPolicy(AttributeService attributeService) {
        this.attributeService = attributeService;
    }

    @Override
    public boolean supports(ObjectChange change) {
        return change.ciClass().code().equals("CodeGroup") && change.type() != ChangeType.CREATE;
    }

    @Override
    public void before(ObjectChange change) {
        String current = ObjectChange.text(change.before(), GROUP_CODE);
        String changed = ObjectChange.text(change.after(), GROUP_CODE);
        if (!current.equals(changed) && attributeService.isCodeGroupUsed(current)) {
            throw ApiException.conflict("속성에서 쓰는 코드 그룹은 삭제하거나 그룹 코드를 바꿀 수 없습니다.");
        }
    }
}
