package io.github.commanea.cmdbserver.dashboard;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 대시보드 API. */
@RestController
class DashboardController {

    private final DashboardService dashboardService;

    DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    /** 첫 화면의 위젯을 계산한다. 볼 수 없는 클래스의 위젯은 빠진다. */
    @GetMapping("/api/v1/dashboard")
    List<WidgetView> widgets() {
        return dashboardService.widgets();
    }
}
