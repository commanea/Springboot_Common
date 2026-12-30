package io.github.commanea.cmdbserver.dashboard;

import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.PermissionSet;
import io.github.commanea.cmdbserver.dashboard.DashboardMapper.WatchCriteria;
import io.github.commanea.cmdbserver.dashboard.DashboardMapper.WatchRow;
import io.github.commanea.cmdbserver.dashboard.WidgetView.Watch;
import io.github.commanea.cmdbserver.dashboard.WidgetView.WatchItem;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.DataType;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Component;

/** 날짜가 다가오거나 기준보다 모자란 객체를 찾는다. */
@Component
class Watcher {

    private final DashboardMapper dashboardMapper;
    private final AlertProperties properties;
    private final Clock clock;

    Watcher(DashboardMapper dashboardMapper, AlertProperties properties, Clock clock) {
        this.dashboardMapper = dashboardMapper;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * 조건에 맞는 객체의 수를 센다.
     *
     * @param catalog     모든 클래스
     * @param widget      알림 위젯
     * @param permissions 볼 사람의 권한
     * @return 수
     */
    long count(ClassCatalog catalog, Widget widget, PermissionSet permissions) {
        return dashboardMapper.countWatched(criteria(catalog, widget, permissions));
    }

    /**
     * 조건에 맞는 객체를 급한 것부터 찾는다.
     *
     * @param catalog     모든 클래스
     * @param widget      알림 위젯
     * @param permissions 볼 사람의 권한
     * @param size        최대 개수
     * @return 결과
     */
    Watch find(ClassCatalog catalog, Widget widget, PermissionSet permissions, int size) {
        WatchCriteria criteria = criteria(catalog, widget, permissions);
        List<WatchItem> items = dashboardMapper.findWatched(criteria, size).stream()
                .map(row -> toItem(catalog, widget, row)).toList();
        boolean due = widget.view() == Widget.View.DUE;
        return new Watch(widget.watch().code(), widget.watch().name(), due ? null : widget.limit().name(),
                due ? text(widget, criteria.from()) : null, due ? text(widget, criteria.until()) : null, items);
    }

    private WatchCriteria criteria(ClassCatalog catalog, Widget widget, PermissionSet permissions) {
        List<String> classIds = catalog.withDescendants(widget.target()).stream()
                .filter(ciClass -> permissions.allows(ciClass, Action.READ)).map(CiClass::id).toList();
        if (widget.view() == Widget.View.SHORTAGE) {
            return new WatchCriteria(classIds, widget.watch().id(), widget.limit().id(), null, null);
        }
        LocalDate today = LocalDate.now(clock.withZone(properties.timeZone()));
        LocalDate last = today.plusDays(widget.days());
        // 날짜는 시간대와 관계없이 UTC 자정으로 저장되어 있다.
        boolean date = widget.watch().dataType() == DataType.DATE;
        Instant from = today.atStartOfDay(date ? ZoneOffset.UTC : properties.timeZone()).toInstant();
        Instant until = date ? last.atStartOfDay(ZoneOffset.UTC).toInstant()
                : last.plusDays(1).atStartOfDay(properties.timeZone()).toInstant().minusSeconds(1);
        return new WatchCriteria(classIds, widget.watch().id(), null, from, until);
    }

    private static WatchItem toItem(ClassCatalog catalog, Widget widget, WatchRow row) {
        String classCode = catalog.byId(row.classId()).code();
        return widget.view() == Widget.View.DUE
                ? new WatchItem(row.id(), classCode, row.name(), text(widget, row.timeValue()), null)
                : new WatchItem(row.id(), classCode, row.name(), plain(row.numberValue()), plain(row.limitValue()));
    }

    private static String plain(BigDecimal number) {
        return number.stripTrailingZeros().toPlainString();
    }

    private static String text(Widget widget, Instant time) {
        return widget.watch().dataType() == DataType.DATE
                ? time.atZone(ZoneOffset.UTC).toLocalDate().toString() : time.toString();
    }
}
