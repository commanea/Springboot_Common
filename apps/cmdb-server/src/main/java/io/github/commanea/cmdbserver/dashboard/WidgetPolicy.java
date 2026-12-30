package io.github.commanea.cmdbserver.dashboard;

import io.github.commanea.cmdbserver.object.ChangeType;
import io.github.commanea.cmdbserver.object.policy.ObjectChange;
import io.github.commanea.cmdbserver.object.policy.ObjectPolicy;
import org.springframework.stereotype.Component;

/** 위젯을 저장할 때 대상 클래스와 항목이 있는지 확인한다. */
@Component
class WidgetPolicy implements ObjectPolicy {

    @Override
    public boolean supports(ObjectChange change) {
        return change.ciClass().code().equals(Widget.CLASS_CODE) && change.type() != ChangeType.DELETE;
    }

    @Override
    public void before(ObjectChange change) {
        Widget.of(change.catalog(), ObjectChange.text(change.after(), "view"),
                ObjectChange.text(change.after(), "target"), ObjectChange.text(change.after(), "groupField"),
                ObjectChange.text(change.after(), "sumField"));
    }
}
