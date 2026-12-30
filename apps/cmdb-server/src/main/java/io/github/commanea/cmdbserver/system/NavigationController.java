package io.github.commanea.cmdbserver.system;

import io.github.commanea.cmdbserver.system.NavigationService.CodeItem;
import io.github.commanea.cmdbserver.system.NavigationService.MenuItem;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 메뉴와 코드 API. */
@RestController
@RequestMapping("/api/v1")
class NavigationController {

    private final NavigationService navigationService;

    NavigationController(NavigationService navigationService) {
        this.navigationService = navigationService;
    }

    @GetMapping("/me/menus")
    List<MenuItem> menus() {
        return navigationService.menus();
    }

    @GetMapping("/codes/{groupCode}")
    List<CodeItem> codes(@PathVariable String groupCode) {
        return navigationService.codes(groupCode);
    }
}
