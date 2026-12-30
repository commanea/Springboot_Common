package io.github.commanea.cmdbserver.object;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUser;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.Ids;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import io.github.commanea.cmdbserver.file.FileService;
import io.github.commanea.cmdbserver.object.policy.ObjectChange;
import io.github.commanea.cmdbserver.object.policy.ObjectPolicy;
import io.github.commanea.cmdbserver.object.value.StoredValue;
import io.github.commanea.cmdbserver.object.value.UniqueKeys;
import io.github.commanea.cmdbserver.object.value.ValueContext;
import io.github.commanea.cmdbserver.object.value.ValueRow;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.time.Clock;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 클래스의 정의에 따라 객체를 관리한다. 클래스마다 다른 규칙은 {@link ObjectPolicy}로 추가한다. */
@Service
public class ObjectService {

    private static final int MAX_ALL = 2000;

    private final CiObjectMapper objectMapper;
    private final ObjectReader objectReader;
    private final ObjectValidator objectValidator;
    private final ObjectCriteriaParser criteriaParser;
    private final ClassCatalogLoader catalogLoader;
    private final FileService fileService;
    private final List<ObjectPolicy> policies;
    private final AccessGuard accessGuard;
    private final CurrentUserProvider currentUserProvider;
    private final AuditService auditService;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    ObjectService(CiObjectMapper objectMapper, ObjectReader objectReader, ObjectValidator objectValidator,
            ObjectCriteriaParser criteriaParser, ClassCatalogLoader catalogLoader, FileService fileService,
            List<ObjectPolicy> policies, AccessGuard accessGuard, CurrentUserProvider currentUserProvider,
            AuditService auditService, JsonMapper jsonMapper, Clock clock) {
        this.objectMapper = objectMapper;
        this.objectReader = objectReader;
        this.objectValidator = objectValidator;
        this.criteriaParser = criteriaParser;
        this.catalogLoader = catalogLoader;
        this.fileService = fileService;
        this.policies = policies;
        this.accessGuard = accessGuard;
        this.currentUserProvider = currentUserProvider;
        this.auditService = auditService;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    /**
     * 클래스의 객체를 나누지 않고 모두 조회한다. 부서나 메뉴처럼 전체를 한 화면에 보여 줄 때 쓴다.
     *
     * @param classCode 클래스 코드
     * @param filters   {@code 항목:연산:값} 형식의 조건
     * @param sort      정렬
     * @return 객체
     */
    @Transactional(readOnly = true)
    public List<ObjectView> all(String classCode, List<String> filters, String sort) {
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(classCode);
        accessGuard.require(ciClass, Action.READ);
        long total = objectMapper.count(criteriaParser.parse(List.of(ciClass), catalog.fields(ciClass), null,
                filters, sort, new PageRequest(0, 1)));
        if (total > MAX_ALL) {
            throw ApiException.conflict("객체가 " + MAX_ALL + "개를 넘어 한꺼번에 볼 수 없습니다. 목록에서 찾아 주세요.");
        }
        return objectReader.readAll(catalog, classCode, filters, sort);
    }

    /**
     * 클래스와 하위 클래스의 객체를 찾는다.
     *
     * @param classCode 클래스 코드
     * @param keyword   검색어
     * @param filters   {@code 항목:연산:값} 형식의 조건
     * @param sort      정렬
     * @param page      페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<ObjectView> search(String classCode, String keyword, List<String> filters, String sort,
            PageRequest page) {
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(classCode);
        accessGuard.require(ciClass, Action.READ);
        ObjectCriteria criteria = criteriaParser.parse(readable(catalog.withDescendants(ciClass)),
                catalog.fields(ciClass), keyword, filters, sort, page);
        List<ObjectView> items = objectReader.toViews(catalog, objectMapper.search(criteria));
        return PageResponse.of(items, objectMapper.count(criteria), page);
    }

    /**
     * 객체 하나를 조회한다.
     *
     * @param id 객체 ID
     * @return 객체
     */
    @Transactional(readOnly = true)
    public ObjectView get(String id) {
        ClassCatalog catalog = catalogLoader.load();
        return view(catalog, find(catalog, id, Action.READ));
    }

    /**
     * 객체를 등록한다.
     *
     * @param classCode 클래스 코드
     * @param request   값
     * @return 등록한 객체
     */
    @Transactional
    public ObjectView create(String classCode, Map<String, JsonNode> request) {
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(classCode);
        accessGuard.require(ciClass, Action.CREATE);
        if (ciClass.abstractClass()) {
            throw ApiException.conflict("추상 클래스에는 객체를 만들 수 없습니다. 하위 클래스를 골라 주세요.");
        }
        String id = Ids.next();
        List<ClassField> fields = catalog.fields(ciClass);
        Map<String, List<StoredValue>> values = objectValidator.validate(fields, request, Map.of(),
                new ValueContext(catalog, id, Set.of()));
        ObjectChange change = new ObjectChange(ChangeType.CREATE, catalog, ciClass, id, Map.of(), values);
        applyBefore(change);
        objectMapper.insert(id, ciClass.id(), title(fields, values), clock.instant(), actorId());
        saveValues(id, fields, values);
        applyAfter(change);
        return finish(catalog, change);
    }

    /**
     * 객체를 수정한다. 요청에 없는 항목은 그대로 둔다.
     *
     * @param id      객체 ID
     * @param request 값과 수정 횟수
     * @return 수정한 객체
     */
    @Transactional
    public ObjectView update(String id, ObjectRequest request) {
        ClassCatalog catalog = catalogLoader.load();
        ObjectRow row = find(catalog, id, Action.UPDATE);
        CiClass ciClass = catalog.byId(row.classId());
        List<ClassField> fields = catalog.fields(ciClass);
        // 버전을 먼저 올려 같은 객체를 동시에 고치는 요청을 막는다. 이름은 검사한 뒤에 정한다.
        updateRow(id, request.version(), row.name());
        Map<String, List<StoredValue>> before = storedValues(id, fields);
        Map<String, List<StoredValue>> changed = objectValidator.validate(fields, request.values(), before,
                new ValueContext(catalog, id, linkedIds(before)));
        Map<String, List<StoredValue>> after = new HashMap<>(before);
        after.putAll(changed);
        ObjectChange change = new ObjectChange(ChangeType.UPDATE, catalog, ciClass, id, before, after);
        applyBefore(change);
        String name = title(fields, after);
        if (!name.equals(row.name())) {
            objectMapper.rename(id, name);
        }
        saveValues(id, fields, changed);
        fileService.detachExcept(id, fileIds(after));
        applyAfter(change);
        return finish(catalog, change);
    }

    /**
     * 여러 객체를 한꺼번에 수정한다. 하나라도 실패하면 모두 되돌린다.
     *
     * @param request 객체별 수정 내용
     * @return 수정한 객체
     */
    @Transactional
    public List<ObjectView> updateAll(BulkUpdateRequest request) {
        return request.items().stream()
                .map(item -> update(item.id(), new ObjectRequest(item.values(), item.version()))).toList();
    }

    /**
     * 객체를 삭제한다.
     *
     * @param id      객체 ID
     * @param version 조회할 때 받은 수정 횟수
     */
    @Transactional
    public void delete(String id, int version) {
        ClassCatalog catalog = catalogLoader.load();
        ObjectRow row = find(catalog, id, Action.DELETE);
        CiClass ciClass = catalog.byId(row.classId());
        ObjectChange change = new ObjectChange(ChangeType.DELETE, catalog, ciClass, id,
                storedValues(id, catalog.fields(ciClass)), Map.of());
        applyBefore(change);
        if (objectMapper.countOtherReferences(id) > 0) {
            throw ApiException.conflict("다른 객체가 참조하고 있어 삭제할 수 없습니다.");
        }
        writeHistory(view(catalog, row), ChangeType.DELETE);
        objectMapper.deleteAllUnique(id);
        objectMapper.deleteAllValues(id);
        fileService.detachExcept(id, Set.of());
        if (objectMapper.delete(id, version) == 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT);
        }
        applyAfter(change);
        auditService.record(AuditEvent.DELETE, true, ciClass.code(), id, null);
    }

    /**
     * 변경 이력을 최근 것부터 조회한다.
     *
     * @param id   객체 ID
     * @param page 페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<ObjectHistory> history(String id, PageRequest page) {
        find(catalogLoader.load(), id, Action.READ);
        List<ObjectHistory> items = objectMapper.findHistory(id, page.offset(), page.size()).stream()
                .map(row -> new ObjectHistory(row.id(), row.actionType(), row.objectVersion(), row.changedAt(),
                        row.changedByName(), jsonMapper.readTree(row.snapshot())))
                .toList();
        return PageResponse.of(items, objectMapper.countHistory(id), page);
    }

    /**
     * 이 객체를 가리키는 객체 중 볼 수 있는 것을 조회한다.
     *
     * @param id   객체 ID
     * @param page 페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<ObjectReference> references(String id, PageRequest page) {
        ClassCatalog catalog = catalogLoader.load();
        find(catalog, id, Action.READ);
        List<String> classIds = readable(catalog.all()).stream().map(CiClass::id).toList();
        return PageResponse.of(objectMapper.findReferences(id, classIds, page.offset(), page.size()),
                objectMapper.countReferences(id, classIds), page);
    }

    private ObjectRow find(ClassCatalog catalog, String id, Action action) {
        ObjectRow row = objectMapper.findById(id).orElseThrow(ApiException::notFound);
        accessGuard.require(catalog.byId(row.classId()), action);
        return row;
    }

    private List<CiClass> readable(Collection<CiClass> classes) {
        return classes.stream().filter(ciClass -> accessGuard.can(ciClass, Action.READ)).toList();
    }

    private String actorId() {
        return currentUserProvider.require().id();
    }

    private void updateRow(String id, int version, String name) {
        if (objectMapper.update(id, version, name, clock.instant(), actorId()) == 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT);
        }
    }

    private Map<String, List<StoredValue>> storedValues(String id, List<ClassField> fields) {
        Map<String, List<ValueRow>> byField = objectMapper.findValues(List.of(id)).stream()
                .collect(Collectors.groupingBy(ValueRow::fieldId));
        Map<String, List<StoredValue>> values = new LinkedHashMap<>();
        for (ClassField field : fields) {
            List<ValueRow> rows = byField.get(field.id());
            if (rows != null) {
                values.put(field.code(), rows.stream().map(ValueRow::toStored).toList());
            }
        }
        return values;
    }

    private static Set<String> linkedIds(Map<String, List<StoredValue>> values) {
        return values.values().stream().flatMap(List::stream)
                .flatMap(value -> Stream.of(value.refObjectId(), value.fileId()))
                .filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private static Set<String> fileIds(Map<String, List<StoredValue>> values) {
        return values.values().stream().flatMap(List::stream).map(StoredValue::fileId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private static String title(List<ClassField> fields, Map<String, List<StoredValue>> values) {
        return fields.stream().filter(ClassField::title).findFirst()
                .map(field -> ObjectChange.text(values, field.code())).orElseThrow();
    }

    private void saveValues(String id, List<ClassField> fields, Map<String, List<StoredValue>> values) {
        for (ClassField field : fields) {
            List<StoredValue> fieldValues = values.get(field.code());
            if (fieldValues == null) {
                continue;
            }
            objectMapper.deleteValues(id, field.id());
            for (int seq = 0; seq < fieldValues.size(); seq++) {
                objectMapper.insertValue(id, field.id(), seq, fieldValues.get(seq));
            }
            if (field.unique()) {
                objectMapper.deleteUnique(id, field.id());
                fieldValues.forEach(value -> objectMapper.insertUnique(field.id(), UniqueKeys.of(value), id));
            }
        }
    }

    private void applyBefore(ObjectChange change) {
        policies.stream().filter(policy -> policy.supports(change)).forEach(policy -> policy.before(change));
    }

    private void applyAfter(ObjectChange change) {
        policies.stream().filter(policy -> policy.supports(change)).forEach(policy -> policy.after(change));
    }

    private ObjectView finish(ClassCatalog catalog, ObjectChange change) {
        ObjectView view = view(catalog, objectMapper.findById(change.objectId()).orElseThrow());
        writeHistory(view, change.type());
        AuditEvent event = change.type() == ChangeType.CREATE ? AuditEvent.CREATE : AuditEvent.UPDATE;
        auditService.record(event, true, view.classCode(), view.id(), null);
        return view;
    }

    private ObjectView view(ClassCatalog catalog, ObjectRow row) {
        return objectReader.toViews(catalog, List.of(row)).get(0);
    }

    private void writeHistory(ObjectView view, ChangeType type) {
        CurrentUser user = currentUserProvider.require();
        objectMapper.insertHistory(new HistoryRow(Ids.next(), view.id(), view.classCode(), view.name(), type,
                view.version(), jsonMapper.writeValueAsString(view.values()), clock.instant(), user.id(),
                user.name()));
    }
}
