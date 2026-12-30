package io.github.commanea.cmdbserver.system;

import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.access.PermissionSet;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.object.ObjectReader;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.value.ReferenceView;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 화면을 그리는 데 필요한 메뉴와 코드를 읽는다. */
@Service
public class NavigationService {

    private static final String SORT = "sortOrder";
    private static final List<String> ENABLED_ONLY = List.of("enabled:eq:true");

    private final ObjectReader objectReader;
    private final ClassCatalogLoader catalogLoader;
    private final CurrentUserProvider currentUserProvider;

    NavigationService(ObjectReader objectReader, ClassCatalogLoader catalogLoader,
            CurrentUserProvider currentUserProvider) {
        this.objectReader = objectReader;
        this.catalogLoader = catalogLoader;
        this.currentUserProvider = currentUserProvider;
    }

    /**
     * 메뉴 하나.
     *
     * @param id       ID
     * @param name     이름
     * @param path     화면 경로. 묶음이면 {@code null}
     * @param icon     아이콘 이름
     * @param parentId 상위 메뉴
     */
    public record MenuItem(String id, String name, String path, String icon, String parentId) {
    }

    /**
     * 고를 수 있는 코드 하나.
     *
     * @param id    코드 객체의 ID
     * @param name  이름
     * @param value 코드 값
     */
    public record CodeItem(String id, String name, String value) {
    }

    /**
     * 볼 수 있는 메뉴를 순서대로 조회한다. 하위 메뉴가 하나도 없는 묶음은 뺀다.
     *
     * @return 메뉴
     */
    @Transactional(readOnly = true)
    public List<MenuItem> menus() {
        ClassCatalog catalog = catalogLoader.load();
        PermissionSet permissions = currentUserProvider.require().permissions();
        List<MenuItem> visible = objectReader.readAll(catalog, "Menu", ENABLED_ONLY, SORT).stream()
                .filter(menu -> isAllowed(catalog, permissions, (String) menu.values().get("resource")))
                .map(NavigationService::toMenuItem).toList();
        Set<String> needed = new HashSet<>();
        visible.stream().filter(menu -> menu.path() != null)
                .forEach(menu -> addWithAncestors(visible, menu, needed));
        return visible.stream().filter(menu -> needed.contains(menu.id())).toList();
    }

    /**
     * 그룹의 사용 중인 코드를 순서대로 조회한다.
     *
     * @param groupCode 코드 그룹
     * @return 코드. 그룹이 없으면 빈 목록
     */
    @Transactional(readOnly = true)
    public List<CodeItem> codes(String groupCode) {
        ClassCatalog catalog = catalogLoader.load();
        return objectReader.readAll(catalog, "CodeGroup", List.of("groupCode:eq:" + groupCode), "name").stream()
                .findFirst()
                .map(group -> objectReader.readAll(catalog, "Code",
                        List.of("codeGroup:eq:" + group.id(), ENABLED_ONLY.get(0)), SORT))
                .orElse(List.of()).stream()
                .map(code -> new CodeItem(code.id(), code.name(), (String) code.values().get("codeValue")))
                .toList();
    }

    private static boolean isAllowed(ClassCatalog catalog, PermissionSet permissions, String resource) {
        if (resource == null) {
            return true;
        }
        if (resource.startsWith(Resources.CLASS_PREFIX)) {
            return catalog.find(resource.substring(Resources.CLASS_PREFIX.length()))
                    .filter(ciClass -> permissions.allows(ciClass, Action.READ)).isPresent();
        }
        return permissions.allows(resource, Action.READ);
    }

    private static MenuItem toMenuItem(ObjectView menu) {
        ReferenceView parent = (ReferenceView) menu.values().get("parent");
        return new MenuItem(menu.id(), menu.name(), (String) menu.values().get("path"),
                (String) menu.values().get("icon"), parent == null ? null : parent.id());
    }

    private static void addWithAncestors(List<MenuItem> menus, MenuItem menu, Set<String> needed) {
        if (needed.add(menu.id())) {
            menus.stream().filter(parent -> Objects.equals(parent.id(), menu.parentId()))
                    .forEach(parent -> addWithAncestors(menus, parent, needed));
        }
    }
}
