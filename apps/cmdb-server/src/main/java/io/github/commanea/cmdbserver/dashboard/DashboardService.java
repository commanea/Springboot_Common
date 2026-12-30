package io.github.commanea.cmdbserver.dashboard;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.dashboard.DashboardMapper.GroupBy;
import io.github.commanea.cmdbserver.dashboard.DashboardMapper.Row;
import io.github.commanea.cmdbserver.dashboard.WidgetView.Bar;
import io.github.commanea.cmdbserver.dashboard.WidgetView.Recent;
import io.github.commanea.cmdbserver.object.ObjectReader;
import io.github.commanea.cmdbserver.object.ObjectService;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import io.github.commanea.cmdbserver.schema.DataType;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 첫 화면의 위젯을 계산한다. */
@Service
public class DashboardService {

    private static final int MAX_BARS = 10;
    private static final PageRequest RECENT = new PageRequest(0, 5);

    private final ObjectReader objectReader;
    private final ObjectService objectService;
    private final DashboardMapper dashboardMapper;
    private final ClassCatalogLoader catalogLoader;
    private final AccessGuard accessGuard;

    DashboardService(ObjectReader objectReader, ObjectService objectService, DashboardMapper dashboardMapper,
            ClassCatalogLoader catalogLoader, AccessGuard accessGuard) {
        this.objectReader = objectReader;
        this.objectService = objectService;
        this.dashboardMapper = dashboardMapper;
        this.catalogLoader = catalogLoader;
        this.accessGuard = accessGuard;
    }

    /**
     * 대상 클래스를 볼 수 있는 위젯을 순서대로 계산한다. 위젯의 이름과 설정은 로그인한 누구에게나 보인다.
     *
     * @return 위젯
     */
    @Transactional(readOnly = true)
    public List<WidgetView> widgets() {
        ClassCatalog catalog = catalogLoader.load();
        return objectReader.readAll(catalog, Widget.CLASS_CODE, List.of("enabled:eq:true"), "sortOrder").stream()
                .map(view -> calculate(catalog, view)).filter(Objects::nonNull).toList();
    }

    private WidgetView calculate(ClassCatalog catalog, ObjectView view) {
        Widget widget;
        try {
            widget = Widget.of(catalog, text(view, "view"), text(view, "target"), text(view, "groupField"),
                    text(view, "sumField"));
        } catch (ApiException e) {
            // 위젯을 만든 뒤에 클래스나 항목이 지워졌다. 나머지 위젯은 보여 준다.
            return null;
        }
        CiClass target = widget.target();
        if (!accessGuard.can(target, Action.READ)) {
            return null;
        }
        List<String> classIds = catalog.withDescendants(target).stream()
                .filter(ciClass -> accessGuard.can(ciClass, Action.READ)).map(CiClass::id).toList();
        String sumFieldId = widget.sum() == null ? null : widget.sum().id();
        BigDecimal total = dashboardMapper.total(classIds, sumFieldId);
        return new WidgetView(view.id(), view.name(), widget.view(), target.code(), target.name(),
                widget.group() == null ? null : widget.group().code(),
                widget.sum() == null ? null : widget.sum().name(), total,
                widget.view() == Widget.View.BAR ? bars(catalog, widget, classIds, sumFieldId, total) : List.of(),
                widget.view() == Widget.View.RECENT ? recent(target) : List.of());
    }

    private List<Bar> bars(ClassCatalog catalog, Widget widget, List<String> classIds, String sumFieldId,
            BigDecimal total) {
        GroupBy groupBy = groupBy(widget);
        List<Row> rows = dashboardMapper.group(classIds, groupBy,
                widget.group() == null ? null : widget.group().id(), sumFieldId, MAX_BARS + 1);
        List<Bar> bars = new ArrayList<>();
        BigDecimal shown = BigDecimal.ZERO;
        for (Row row : rows.subList(0, Math.min(rows.size(), MAX_BARS))) {
            bars.add(toBar(catalog, widget, groupBy, row));
            shown = shown.add(row.amount());
        }
        if (rows.size() > MAX_BARS) {
            bars.add(new Bar(null, null, true, total.subtract(shown)));
        }
        return bars;
    }

    private static GroupBy groupBy(Widget widget) {
        if (widget.group() == null) {
            return GroupBy.CLASS;
        }
        return widget.group().dataType().isReference() ? GroupBy.REFERENCE : GroupBy.TEXT;
    }

    private static Bar toBar(ClassCatalog catalog, Widget widget, GroupBy groupBy, Row row) {
        if (row.itemKey() == null) {
            return new Bar(null, null, false, row.amount());
        }
        return switch (groupBy) {
            case CLASS -> {
                CiClass ciClass = catalog.byId(row.itemKey());
                yield new Bar(ciClass.name(), ciClass.code(), false, row.amount());
            }
            case REFERENCE -> new Bar(row.itemName(), row.itemKey(), false, row.amount());
            case TEXT -> {
                if (widget.group().dataType() == DataType.BOOLEAN) {
                    boolean yes = row.itemKey().equals("Y");
                    yield new Bar(yes ? "예" : "아니오", String.valueOf(yes), false, row.amount());
                }
                yield new Bar(row.itemKey(), row.itemKey(), false, row.amount());
            }
        };
    }

    private List<Recent> recent(CiClass target) {
        return objectService.search(target.code(), null, List.of(), "updatedAt,desc", RECENT).items().stream()
                .map(object -> new Recent(object.id(), object.classCode(), object.name(), object.updatedAt(),
                        object.updatedByName()))
                .toList();
    }

    private static String text(ObjectView view, String field) {
        return (String) view.values().get(field);
    }
}
