package io.github.commanea.cmdbserver.dashboard;

import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.access.PermissionSet;
import io.github.commanea.cmdbserver.dashboard.DashboardMapper.Recipient;
import io.github.commanea.cmdbserver.dashboard.WidgetView.Watch;
import io.github.commanea.cmdbserver.dashboard.WidgetView.WatchItem;
import io.github.commanea.cmdbserver.mail.MailService;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.value.ReferenceView;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 알림 위젯의 조건에 새로 해당하는 객체를 정해진 역할의 사용자에게 메일로 알린다. 같은 객체는 벗어났다가 다시 해당할 때만 또 알린다. */
@Component
public class AlertMailer {

    private static final Logger log = LoggerFactory.getLogger(AlertMailer.class);
    /** 위젯 하나에서 한 번에 살피는 수. 나머지는 앞의 것이 처리된 뒤에 알린다. */
    private static final int MAX_ITEMS = 500;

    private final DashboardService dashboardService;
    private final Watcher watcher;
    private final DashboardMapper dashboardMapper;
    private final GrantMapper grantMapper;
    private final ClassCatalogLoader catalogLoader;
    private final MailService mailService;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    AlertMailer(DashboardService dashboardService, Watcher watcher, DashboardMapper dashboardMapper,
            GrantMapper grantMapper, ClassCatalogLoader catalogLoader, MailService mailService,
            TransactionTemplate transactionTemplate, Clock clock) {
        this.dashboardService = dashboardService;
        this.watcher = watcher;
        this.dashboardMapper = dashboardMapper;
        this.grantMapper = grantMapper;
        this.catalogLoader = catalogLoader;
        this.mailService = mailService;
        this.transactionTemplate = transactionTemplate;
        this.clock = clock;
    }

    /** 보낼 메일 하나. */
    private record Message(String to, String subject, String text) {
    }

    /** 정해진 때에 새로 해당하는 것을 알린다. */
    @Scheduled(cron = "${cmdb.alert.cron}", zone = "${cmdb.alert.time-zone}")
    public void send() {
        if (!mailService.isAvailable()) {
            return;
        }
        for (ObjectView view : dashboardService.enabledWidgets()) {
            try {
                // 보낸 것을 먼저 저장한다. 서버가 여러 대이면 먼저 저장한 한 대만 보낸다.
                List<Message> messages = transactionTemplate.execute(status -> prepare(view));
                messages.forEach(message -> mailService.send(message.to(), message.subject(), message.text()));
            } catch (DuplicateKeyException e) {
                log.debug("다른 서버가 이미 알렸습니다: {}", view.name());
            }
        }
    }

    private List<Message> prepare(ObjectView view) {
        ClassCatalog catalog = catalogLoader.load();
        Widget widget = DashboardService.toWidget(catalog, view).orElse(null);
        List<String> roleIds = roleIds(view);
        if (widget == null || !widget.view().isAlert() || roleIds.isEmpty()) {
            return List.of();
        }
        List<Recipient> recipients = dashboardMapper.findRecipients(roleIds);
        List<Message> messages = new ArrayList<>();
        Set<String> sent = new HashSet<>(dashboardMapper.findSent(view.id()));
        Set<String> matched = new HashSet<>();
        Set<String> added = new HashSet<>();
        for (Recipient recipient : recipients) {
            PermissionSet permissions = new PermissionSet(Set.copyOf(grantMapper.findByUser(recipient.userId())));
            if (!widget.isReadable(permissions)) {
                continue;
            }
            Watch watch = watcher.find(catalog, widget, permissions, MAX_ITEMS);
            watch.items().forEach(item -> matched.add(item.id()));
            List<WatchItem> fresh = watch.items().stream().filter(item -> !sent.contains(item.id())).toList();
            if (!fresh.isEmpty()) {
                fresh.forEach(item -> added.add(item.id()));
                messages.add(new Message(recipient.email(), view.name() + " " + fresh.size() + "건",
                        text(watch, fresh)));
            }
        }
        added.stream().sorted().forEach(id -> dashboardMapper.insertSent(view.id(), id, clock.instant()));
        sent.stream().filter(id -> !matched.contains(id)).forEach(id -> dashboardMapper.deleteSent(view.id(), id));
        return messages;
    }

    private static List<String> roleIds(ObjectView view) {
        return view.values().get("mailRoles") instanceof List<?> roles
                ? roles.stream().map(ReferenceView.class::cast).map(ReferenceView::id).toList() : List.of();
    }

    private String text(Watch watch, List<WatchItem> items) {
        return items.stream().map(item -> "- " + item.name() + " (" + watch.fieldName() + " " + item.value()
                        + (item.limit() == null ? "" : ", " + watch.limitName() + " " + item.limit()) + ")\n  "
                        + mailService.link("/objects/" + item.classCode() + "/" + item.id()))
                .collect(Collectors.joining("\n"));
    }
}
