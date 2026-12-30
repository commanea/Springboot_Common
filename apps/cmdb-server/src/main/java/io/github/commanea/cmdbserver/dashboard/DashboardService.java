package io.github.commanea.cmdbserver.dashboard;

import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.access.PermissionSet;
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
import java.util.Optional;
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
    private final CurrentUserProvider currentUserProvider;
    private final Watcher watcher;

    DashboardService(ObjectReader objectReader, ObjectService objectService, DashboardMapper dashboardMapper,
            ClassCatalogLoader catalogLoader, CurrentUserProvider currentUserProvider, Watcher watcher) {
        this.objectReader = objectReader;
        this.objectService = objectService;
        this.dashboardMapper = dashboardMapper;
        this.catalogLoader = catalogLoader;
        this.currentUserProvider = currentUserProvider;
        this.watcher = watcher;
    }

    /**
     * 대상 클래스를 볼 수 있는 위젯을 순서대로 계산한다. 위젯의 이름과 설정은 로그인한 누구에게나 보인다.
     *
     * @return 위젯
     */
    @Transactional(readOnly = true)
    public List<WidgetView> widgets() {
        ClassCatalog catalog = catalogLoader.load();
        return enabledWidgets().stream()
                .map(view -> calculate(catalog, view)).filter(Objects::nonNull).toList();
    }

    /**
     * 사용 중인 위젯을 모두 읽는다. 권한은 확인하지 않는다.
     *
     * @return 위젯 객체
     */
    List<ObjectView> enabledWidgets() {
        return objectReader.readAll(catalogLoader.load(), Widget.CLASS_CODE, List.of("enabled:eq:true"), "sortOrder");
    }

    /**
     * 저장된 위젯을 해석한다.
     *
     * @param catalog 모든 클래스
     * @param view    위젯 객체
     * @return 위젯. 만든 뒤에 클래스나 항목이 지워졌으면 비어 있다
     */
    static Optional<Widget> toWidget(ClassCatalog catalog, ObjectView view) {
        try {
            return Optional.of(Widget.of(catalog, code -> Objects.toString(view.values().get(code), null)));
        } catch (ApiException e) {
            return Optional.empty();
        }
    }

    private WidgetView calculate(ClassCatalog catalog, ObjectView view) {
        PermissionSet permissions = currentUserProvider.require().permissions();
        Widget widget = toWidget(catalog, view).filter(item -> item.isReadable(permissions)).orElse(null);
        if (widget == null) {
            return null;
        }
        CiClass target = widget.target();
        if (widget.view().isAlert()) {
            return new WidgetView(view.id(), view.name(), widget.view(), target.code(), target.name(), null, null,
                    BigDecimal.valueOf(watcher.count(catalog, widget, permissions)), List.of(), List.of(),
                    watcher.find(catalog, widget, permissions, RECENT.size()));
        }
        List<String> classIds = catalog.withDescendants(target).stream()
                .filter(ciClass -> permissions.allows(ciClass, Action.READ)).map(CiClass::id).toList();
        String sumFieldId = widget.sum() == null ? null : widget.sum().id();
        BigDecimal total = dashboardMapper.total(classIds, sumFieldId);
        return new WidgetView(view.id(), view.name(), widget.view(), target.code(), target.name(),
                widget.group() == null ? null : widget.group().code(),
                widget.sum() == null ? null : widget.sum().name(), total,
                widget.view() == Widget.View.BAR ? bars(catalog, widget, classIds, sumFieldId, total) : List.of(),
                widget.view() == Widget.View.RECENT ? recent(target) : List.of(), null);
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
}
