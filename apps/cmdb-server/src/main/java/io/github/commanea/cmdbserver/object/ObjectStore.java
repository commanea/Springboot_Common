package io.github.commanea.cmdbserver.object;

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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 클래스의 정의에 따라 객체를 저장하고 읽는다. 클래스마다 다른 규칙은 {@link ObjectPolicy}로 추가한다.
 *
 * <p>권한은 확인하지 않는다. 클래스 권한으로 다루는 요청은 {@link ObjectService}를 쓰고, 게시판처럼 권한 규칙이 다른 기능만
 * 스스로 권한을 확인한 뒤 직접 쓴다.
 */
@Component
public class ObjectStore {

    private static final int MAX_ALL = 2000;

    private final CiObjectMapper objectMapper;
    private final ObjectReader objectReader;
    private final ObjectValidator objectValidator;
    private final ObjectCriteriaParser criteriaParser;
    private final ClassCatalogLoader catalogLoader;
    private final FileService fileService;
    private final List<ObjectPolicy> policies;
    private final CurrentUserProvider currentUserProvider;
    private final AuditService auditService;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    ObjectStore(CiObjectMapper objectMapper, ObjectReader objectReader, ObjectValidator objectValidator,
            ObjectCriteriaParser criteriaParser, ClassCatalogLoader catalogLoader, FileService fileService,
            List<ObjectPolicy> policies, CurrentUserProvider currentUserProvider,
            AuditService auditService, JsonMapper jsonMapper, Clock clock) {
        this.objectMapper = objectMapper;
        this.objectReader = objectReader;
        this.objectValidator = objectValidator;
        this.criteriaParser = criteriaParser;
        this.catalogLoader = catalogLoader;
        this.fileService = fileService;
        this.policies = policies;
        this.currentUserProvider = currentUserProvider;
        this.auditService = auditService;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    /**
     * 클래스의 객체를 나누지 않고 모두 조회한다. 부서나 메뉴처럼 전체를 한 화면에 보여 줄 때 쓴다.
     *
     * @param classCode 클래스 코드
     * @param usable    조건과 정렬에 쓸 수 있는 항목을 고르는 조건
     * @param filters   {@code 항목:연산:값} 형식의 조건
     * @param sort      정렬
     * @return 객체
     */
    @Transactional(readOnly = true)
    public List<ObjectView> all(String classCode, Predicate<ClassField> usable, List<String> filters, String sort) {
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(classCode);
        long total = objectMapper.count(criteriaParser.parse(List.of(ciClass),
                catalog.fields(ciClass).stream().filter(usable).toList(), null, filters, sort,
                new PageRequest(0, 1)));
        if (total > MAX_ALL) {
            throw ApiException.conflict("객체가 " + MAX_ALL + "개를 넘어 한꺼번에 볼 수 없습니다. 목록에서 찾아 주세요.");
        }
        return objectReader.readAll(catalog, classCode, filters, sort);
    }

    /**
     * 클래스와 하위 클래스의 객체를 찾는다.
     *
     * @param classCode 클래스 코드
     * @param readable  결과에 넣을 클래스를 고르는 조건
     * @param usable    검색어, 조건, 정렬에 쓸 수 있는 항목을 고르는 조건
     * @param keyword   검색어
     * @param filters   {@code 항목:연산:값} 형식의 조건
     * @param sort      정렬
     * @param page      페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<ObjectView> search(String classCode, Predicate<CiClass> readable,
            Predicate<ClassField> usable, String keyword, List<String> filters, String sort, PageRequest page) {
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(classCode);
        ObjectCriteria criteria = criteriaParser.parse(
                catalog.withDescendants(ciClass).stream().filter(readable).toList(),
                catalog.fields(ciClass).stream().filter(usable).toList(), keyword, filters, sort, page);
        List<ObjectView> items = objectReader.toViews(catalog, objectMapper.search(criteria));
        return PageResponse.of(items, objectMapper.count(criteria), page);
    }

    /**
     * 객체의 클래스를 찾는다.
     *
     * @param id 객체 ID
     * @return 클래스
     */
    @Transactional(readOnly = true)
    public CiClass classOf(String id) {
        return catalogLoader.load().byId(find(id).classId());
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
        return view(catalog, find(id));
    }

    /**
     * 객체를 등록한다.
     *
     * @param classCode 클래스 코드
     * @param request   값
     * @param trusted   볼 권한을 다시 확인하지 않고 연결할 객체의 ID. 부르는 쪽에서 이미 확인한 것만 넣는다
     * @return 등록한 객체
     */
    @Transactional
    public ObjectView create(String classCode, Map<String, JsonNode> request, Set<String> trusted) {
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(classCode);
        if (ciClass.abstractClass()) {
            throw ApiException.conflict("추상 개체유형에는 객체를 만들 수 없습니다. 하위 개체유형을 골라 주세요.");
        }
        return create(Ids.next(), catalog, ciClass, request, trusted);
    }

    private ObjectView create(String id, ClassCatalog catalog, CiClass ciClass, Map<String, JsonNode> request,
            Set<String> trusted) {
        List<ClassField> fields = catalog.fields(ciClass);
        Map<String, List<StoredValue>> values = objectValidator.validate(fields, request, Map.of(),
                new ValueContext(catalog, id, trusted));
        ObjectChange change = new ObjectChange(ChangeType.CREATE, catalog, ciClass, id, Map.of(), values);
        applyBefore(change);
        objectMapper.insert(id, ciClass.id(), title(fields, values), clock.instant(), actorId());
        saveValues(id, fields, Map.of(), values);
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
        ObjectRow row = find(id);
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
        saveValues(id, fields, before, changed);
        fileService.detachExcept(id, fileIds(after));
        applyAfter(change);
        return finish(catalog, change);
    }

    /**
     * 지금 값을 보고 새 값을 정한다. 여러 요청이 같은 객체를 계산해 바꿔도 차례로 처리되어 어긋나지 않는다.
     *
     * @param id     객체 ID
     * @param change 지금 객체를 받아 바꿀 항목의 값을 돌려주는 계산
     * @return 수정한 객체
     */
    @Transactional
    public ObjectView modify(String id, Function<ObjectView, Map<String, JsonNode>> change) {
        objectMapper.lock(id).orElseThrow(ApiException::notFound);
        ObjectView current = get(id);
        return update(id, new ObjectRequest(change.apply(current), current.version()));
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
        ObjectRow row = find(id);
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
        find(id);
        List<ObjectHistory> items = objectMapper.findHistory(id, page.offset(), page.size()).stream()
                .map(row -> new ObjectHistory(row.id(), row.actionType(), row.objectVersion(), row.changedAt(),
                        row.changedByName(), jsonMapper.readTree(row.snapshot())))
                .toList();
        return PageResponse.of(items, objectMapper.countHistory(id), page);
    }

    /**
     * 이 객체를 가리키는 객체를 조회한다.
     *
     * @param id       객체 ID
     * @param readable 결과에 넣을 클래스를 고르는 조건
     * @param hiddenFieldIds 결과에서 뺄 항목
     * @param page     페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<ObjectReference> references(String id, Predicate<CiClass> readable,
            Set<String> hiddenFieldIds, PageRequest page) {
        ClassCatalog catalog = catalogLoader.load();
        find(id);
        List<String> classIds = catalog.all().stream().filter(readable).map(CiClass::id).toList();
        return PageResponse.of(objectMapper.findReferences(id, classIds, hiddenFieldIds, page.offset(), page.size()),
                objectMapper.countReferences(id, classIds, hiddenFieldIds), page);
    }

    /**
     * 삭제한 뒤 되살리지 않은 객체를 최근 것부터 조회한다.
     *
     * @param classCode 클래스 코드
     * @param readable  결과에 넣을 클래스를 고르는 조건
     * @param page      페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<DeletedObject> deleted(String classCode, Predicate<CiClass> readable, PageRequest page) {
        ClassCatalog catalog = catalogLoader.load();
        List<String> codes = catalog.withDescendants(catalog.require(classCode)).stream().filter(readable)
                .map(CiClass::code).toList();
        return PageResponse.of(objectMapper.findDeleted(codes, page.offset(), page.size()),
                objectMapper.countDeleted(codes), page);
    }

    /**
     * 삭제한 객체의 클래스를 찾는다.
     *
     * @param id 객체 ID
     * @return 클래스 코드
     */
    @Transactional(readOnly = true)
    public String deletedClassCode(String id) {
        return lastDeletion(id).classCode();
    }

    /**
     * 삭제할 때의 값으로 객체를 되살린다. ID가 같으므로 변경 이력이 이어진다. 지금의 클래스에 없는 항목은 버리고, 나머지 규칙은
     * 새로 등록할 때와 같이 확인한다.
     *
     * @param id 객체 ID
     * @return 되살린 결과
     */
    @Transactional
    public RestoreResult restore(String id) {
        HistoryRow deletion = lastDeletion(id);
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(deletion.classCode());
        Snapshot snapshot = new Snapshot(jsonMapper.readTree(deletion.snapshot()), catalog.fields(ciClass),
                fileId -> fileService.isDetachedFrom(fileId, id));
        ObjectView restored = create(id, catalog, ciClass, snapshot.toRequest(), Set.of());
        auditService.record(AuditEvent.RESTORE, true, ciClass.code(), id, null);
        return new RestoreResult(restored, snapshot.lostFiles());
    }

    private HistoryRow lastDeletion(String id) {
        if (objectMapper.findById(id).isPresent()) {
            throw ApiException.conflict("삭제되지 않은 객체입니다.");
        }
        return objectMapper.findHistory(id, 0, 1).stream().findFirst()
                .filter(row -> row.actionType() == ChangeType.DELETE).orElseThrow(ApiException::notFound);
    }

    private ObjectRow find(String id) {
        return objectMapper.findById(id).orElseThrow(ApiException::notFound);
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

    private void saveValues(String id, List<ClassField> fields, Map<String, List<StoredValue>> before,
            Map<String, List<StoredValue>> values) {
        for (ClassField field : fields) {
            List<StoredValue> fieldValues = values.get(field.code());
            if (fieldValues == null) {
                continue;
            }
            boolean replacing = before.containsKey(field.code());
            if (replacing) {
                objectMapper.deleteValues(id, field.id());
            }
            for (int seq = 0; seq < fieldValues.size(); seq++) {
                objectMapper.insertValue(id, field.id(), seq, fieldValues.get(seq));
            }
            if (field.unique()) {
                if (replacing) {
                    objectMapper.deleteUnique(id, field.id());
                }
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
