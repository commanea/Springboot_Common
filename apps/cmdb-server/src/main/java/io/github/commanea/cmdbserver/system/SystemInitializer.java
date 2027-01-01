package io.github.commanea.cmdbserver.system;

import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.AdministratorGuard;
import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.Grant;
import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.access.PermissionSet;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.auth.PasswordService;
import io.github.commanea.cmdbserver.auth.SecurityProperties;
import io.github.commanea.cmdbserver.object.ObjectRequest;
import io.github.commanea.cmdbserver.object.ObjectService;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.value.ReferenceView;
import io.github.commanea.cmdbserver.schema.AttributeRequest;
import io.github.commanea.cmdbserver.schema.AttributeService;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.ClassRequest;
import io.github.commanea.cmdbserver.schema.ClassRequest.FieldRequest;
import io.github.commanea.cmdbserver.schema.ClassResponse;
import io.github.commanea.cmdbserver.schema.ClassService;
import io.github.commanea.cmdbserver.schema.DataType;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 빈 DB에 시스템 클래스, 기본 메뉴와 코드, 첫 관리자를 만든다. 단계마다 한 번만 넣는다. */
@Component
class SystemInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SystemInitializer.class);
    private static final String ADMIN = "admin";
    private static final String CODE_GROUP = "POSITION";

    private final AttributeService attributeService;
    private final ClassService classService;
    private final ClassCatalogLoader catalogLoader;
    private final ObjectService objectService;
    private final GrantMapper grantMapper;
    private final AdministratorGuard administratorGuard;
    private final PasswordService passwordService;
    private final SecurityProperties securityProperties;
    private final TransactionTemplate transactionTemplate;
    private final JsonMapper jsonMapper;
    private final SetupMapper setupMapper;
    private final Clock clock;

    SystemInitializer(AttributeService attributeService, ClassService classService, ClassCatalogLoader catalogLoader,
            ObjectService objectService, GrantMapper grantMapper, AdministratorGuard administratorGuard,
            PasswordService passwordService, SecurityProperties securityProperties,
            TransactionTemplate transactionTemplate, JsonMapper jsonMapper, SetupMapper setupMapper, Clock clock) {
        this.attributeService = attributeService;
        this.classService = classService;
        this.catalogLoader = catalogLoader;
        this.objectService = objectService;
        this.grantMapper = grantMapper;
        this.administratorGuard = administratorGuard;
        this.passwordService = passwordService;
        this.securityProperties = securityProperties;
        this.transactionTemplate = transactionTemplate;
        this.jsonMapper = jsonMapper;
        this.setupMapper = setupMapper;
        this.clock = clock;
    }

    /** 서비스의 권한 검사를 그대로 거치도록 모든 권한을 가진 시스템 사용자로 실행한다. */
    @Override
    public void run(ApplicationArguments arguments) {
        CurrentUser system = new CurrentUser(null, "system", "시스템", null, false, false,
                new PermissionSet(Set.of(new Grant(Resources.ALL, Action.READ))));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(system, null, List.of()));
        SecurityContextHolder.setContext(context);
        try {
            transactionTemplate.executeWithoutResult(status -> initialize());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void initialize() {
        administratorGuard.lock();
        Set<Integer> applied = setupMapper.findSteps();
        if (!applied.contains(1)) {
            // 단계를 기록하기 전에 만든 DB에는 시스템 클래스가 이미 있다.
            if (catalogLoader.load().find("User").isEmpty()) {
                createSchema();
                createMenus();
                createCodes();
                createAdministrator();
            }
            setupMapper.insert(1, clock.instant());
        }
        if (!applied.contains(2)) {
            createSystemScreens();
            setupMapper.insert(2, clock.instant());
        }
        if (!applied.contains(3)) {
            createBoards();
            setupMapper.insert(3, clock.instant());
        }
        if (!applied.contains(4)) {
            createDashboard();
            setupMapper.insert(4, clock.instant());
        }
        if (!applied.contains(5)) {
            addAlertFields();
            setupMapper.insert(5, clock.instant());
        }
        if (!applied.contains(6)) {
            renameClassMenu();
            setupMapper.insert(6, clock.instant());
        }
    }

    /** 공통 코드, 접속 세션, 감사 기록 화면의 메뉴를 더한다. 앞 단계의 코드 메뉴는 합쳐진 화면으로 바꾼다. */
    private void createSystemScreens() {
        String system = findMenu("/objects/User").map(SystemInitializer::parentId).orElse(null);
        findMenu("/objects/CodeGroup").ifPresent(menu ->
                updateMenu(menu, Map.of("name", "공통 코드", "path", "/codes", "resource", "class:Code")));
        findMenu("/objects/Code").ifPresent(menu -> objectService.delete(menu.id(), menu.version()));
        menu("접속 세션", "/sessions", "monitor", "security", 70, system);
        menu("감사 기록", "/audit-logs", "history", "audit", 80, system);
    }

    /** 게시판, 글, 댓글 클래스와 처음 쓸 게시판 두 개를 만든다. */
    private void createBoards() {
        Map<String, String> ids = existingAttributes("text", "yesNo", "sortNumber", "file", "refRole");
        addAttribute(ids, SystemClasses.RICH_TEXT);
        addAttribute(ids, SystemClasses.PARAGRAPH);
        classService.create(SystemClasses.board(ids), true);
        addAttribute(ids, SystemClasses.reference("Board", "게시판"));
        classService.create(SystemClasses.post(ids), true);
        addAttribute(ids, SystemClasses.reference("Post", "게시글"));
        classService.create(SystemClasses.comment(ids), true);
        List<String> administrators = objectService.all("Role", List.of(), "createdAt").stream().map(ObjectView::id)
                .filter(role -> new PermissionSet(Set.copyOf(grantMapper.findByRole(role))).isAdministrator())
                .toList();
        board("공지사항", "모두에게 알리는 글", 10, administrators);
        board("자유게시판", "자유롭게 쓰는 글", 20, List.of());
        menu("게시판", "/boards", "clipboard", null, 10, null);
        String system = findMenu("/objects/User").map(SystemInitializer::parentId).orElse(null);
        menu("게시판 관리", "/objects/Board", "clipboard", Resources.BOARD, 90, system);
    }

    /** 첫 화면의 위젯 클래스와, 자산관리 같은 기본 구성을 설치하는 메뉴를 만든다. */
    private void createDashboard() {
        Map<String, String> ids = existingAttributes("text", "codeText", "yesNo", "sortNumber");
        addAttribute(ids, SystemClasses.WIDGET_VIEW);
        classService.create(SystemClasses.widget(ids), true);
        String schema = findMenu("/classes").map(SystemInitializer::parentId).orElse(null);
        menu("기본 구성", "/packs", "package", Resources.SCHEMA, 30, schema);
    }

    /** 위젯이 날짜와 기준값을 살피고 메일로 알릴 수 있게 항목을 더한다. */
    private void addAlertFields() {
        Map<String, String> ids = existingAttributes("codeText", "sortNumber", "refRole");
        ClassResponse widget = classService.get("Widget");
        List<FieldRequest> fields = new ArrayList<>(widget.fields().stream().map(SystemInitializer::keep).toList());
        fields.addAll(SystemClasses.alertFields(ids));
        CiClass definition = widget.definition();
        classService.update(definition.code(), new ClassRequest(definition.code(), definition.name(),
                definition.description(), definition.icon(), null, false, definition.sortOrder(),
                definition.readAudited(), fields, definition.version()));
    }

    /** 앞 버전에서 만든 "클래스" 메뉴의 이름을 바꾼다. 관리자가 직접 바꾼 이름은 그대로 둔다. */
    private void renameClassMenu() {
        findMenu("/classes").filter(menu -> menu.name().equals("클래스"))
                .ifPresent(menu -> updateMenu(menu, Map.of("name", "개체유형")));
    }

    private static FieldRequest keep(ClassField field) {
        return new FieldRequest(field.id(), field.code(), field.name(), field.attributeId(), field.title(),
                field.required(), field.unique(), field.multiple(), field.searchable(), field.listed(),
                field.restricted());
    }

    private Map<String, String> existingAttributes(String... codes) {
        Map<String, String> ids = new HashMap<>();
        for (String code : codes) {
            attributeService.findByCode(code).ifPresent(attribute -> ids.put(code, attribute.id()));
        }
        return ids;
    }

    private void board(String name, String description, int order, List<String> writeRoles) {
        create("Board", Map.of("name", name, "description", description, "writeRoles", writeRoles,
                "commentable", true, "attachable", true, "sortOrder", order, "enabled", true));
    }

    private Optional<ObjectView> findMenu(String path) {
        return objectService.all("Menu", List.of("path:eq:" + path), "createdAt").stream().findFirst();
    }

    private static String parentId(ObjectView menu) {
        return menu.values().get("parent") instanceof ReferenceView parent ? parent.id() : null;
    }

    private void updateMenu(ObjectView menu, Map<String, Object> values) {
        objectService.update(menu.id(), new ObjectRequest(toNodes(values), menu.version()));
    }

    private void createSchema() {
        Map<String, String> ids = new HashMap<>();
        SystemClasses.BASIC_ATTRIBUTES.forEach(attribute -> addAttribute(ids, attribute));
        classService.create(SystemClasses.role(ids), true);
        createTree(ids, SystemClasses.department(ids), "상위 부서");
        createTree(ids, SystemClasses.menu(ids), "상위 메뉴");
        classService.create(SystemClasses.codeGroup(ids), true);
        addAttribute(ids, SystemClasses.reference("CodeGroup", "코드 그룹"));
        classService.create(SystemClasses.code(ids), true);
        addAttribute(ids, SystemClasses.reference("Role", "역할"));
        addAttribute(ids, new AttributeRequest("codePosition", "직위", null, DataType.CODE, null, CODE_GROUP, null, null,
                null, null, 0));
        classService.create(SystemClasses.user(ids), true);
        addAttribute(ids, SystemClasses.reference("User", "사용자"));
    }

    private void addAttribute(Map<String, String> ids, AttributeRequest attribute) {
        ids.put(attribute.code(), attributeService.create(attribute, true).id());
    }

    /** 자신을 가리키는 항목은 클래스가 있어야 만들 수 있으므로, 클래스를 만든 뒤에 더한다. */
    private void createTree(Map<String, String> ids, ClassRequest request, String parentName) {
        List<FieldRequest> fields = classService.create(request, true).fields().stream()
                .map(SystemInitializer::keep)
                .collect(Collectors.toCollection(ArrayList::new));
        AttributeRequest reference = SystemClasses.reference(request.code(), request.name());
        addAttribute(ids, reference);
        fields.add(1, SystemClasses.parent(ids, parentName, reference.code()));
        classService.update(request.code(), new ClassRequest(request.code(), request.name(), request.description(),
                request.icon(), null, false, request.sortOrder(), request.readAudited(), fields, 0));
    }

    private void createMenus() {
        String system = menu("시스템 관리", null, "settings", null, 90, null);
        menu("사용자", "/objects/User", "user", "class:User", 10, system);
        menu("역할과 권한", "/objects/Role", "shield", "security", 20, system);
        menu("부서", "/objects/Department", "network", "class:Department", 30, system);
        menu("코드 그룹", "/objects/CodeGroup", "folder", "class:CodeGroup", 40, system);
        menu("코드", "/objects/Code", "tag", "class:Code", 50, system);
        menu("메뉴", "/objects/Menu", "menu", "class:Menu", 60, system);
        String schema = menu("데이터 모델", null, "database", null, 80, null);
        menu("개체유형", "/classes", "boxes", "schema", 10, schema);
        menu("속성", "/attributes", "sliders", "schema", 20, schema);
    }

    private String menu(String name, String path, String icon, String resource, int order, String parentId) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("name", name);
        values.put("path", path);
        values.put("icon", icon);
        values.put("resource", resource);
        values.put("sortOrder", order);
        values.put("enabled", true);
        values.put("parent", parentId);
        return create("Menu", values).id();
    }

    private void createCodes() {
        String group = create("CodeGroup", Map.of("name", "직위", "groupCode", CODE_GROUP)).id();
        List<String> positions = List.of("사원", "대리", "과장", "차장", "부장", "임원");
        for (int i = 0; i < positions.size(); i++) {
            create("Code", Map.of("name", positions.get(i), "codeGroup", group, "codeValue", "P" + (i + 1),
                    "sortOrder", (i + 1) * 10, "enabled", true));
        }
    }

    private void createAdministrator() {
        String role = create("Role", Map.of("name", "ADMIN", "description", "모든 기능을 쓸 수 있는 관리자")).id();
        for (Action action : Action.values()) {
            grantMapper.insert(role, new Grant(Resources.ALL, action));
        }
        String user = create("User", Map.of("name", "관리자", "loginId", ADMIN, "roles", List.of(role),
                "enabled", true)).id();
        String configured = securityProperties.initialAdminPassword();
        if (configured != null && !configured.isBlank()) {
            passwordService.issue(user, configured);
            log.info("관리자 계정 {}을 CMDB_ADMIN_PASSWORD의 비밀번호로 만들었습니다.", ADMIN);
        } else {
            log.warn("관리자 계정을 만들었습니다. 로그인 ID: {}, 임시 비밀번호: {} (첫 로그인 때 바꿔야 합니다)",
                    ADMIN, passwordService.issueTemporary(user));
        }
    }

    private ObjectView create(String classCode, Map<String, Object> values) {
        return objectService.create(classCode, toNodes(values));
    }

    private Map<String, JsonNode> toNodes(Map<String, Object> values) {
        Map<String, JsonNode> nodes = new LinkedHashMap<>();
        values.forEach((code, value) -> nodes.put(code, jsonMapper.valueToTree(value)));
        return nodes;
    }
}
