package io.github.commanea.cmdbserver.schema;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.access.GrantMapper;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.Ids;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.schema.ClassRequest.FieldRequest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 클래스와 항목을 관리한다. */
@Service
public class ClassService {

    private static final String TARGET = "Class";
    private static final String USER = "User";

    private final ClassMapper classMapper;
    private final AttributeMapper attributeMapper;
    private final ClassCatalogLoader catalogLoader;
    private final UniqueValueIndex uniqueValueIndex;
    private final GrantMapper grantMapper;
    private final AccessGuard accessGuard;
    private final CurrentUserProvider currentUserProvider;
    private final AuditService auditService;

    ClassService(ClassMapper classMapper, AttributeMapper attributeMapper, ClassCatalogLoader catalogLoader,
            UniqueValueIndex uniqueValueIndex, GrantMapper grantMapper, AccessGuard accessGuard,
            CurrentUserProvider currentUserProvider, AuditService auditService) {
        this.classMapper = classMapper;
        this.attributeMapper = attributeMapper;
        this.catalogLoader = catalogLoader;
        this.uniqueValueIndex = uniqueValueIndex;
        this.grantMapper = grantMapper;
        this.accessGuard = accessGuard;
        this.currentUserProvider = currentUserProvider;
        this.auditService = auditService;
    }

    /**
     * 볼 수 있는 클래스를 모두 조회한다.
     *
     * @return 클래스와 항목
     */
    @Transactional(readOnly = true)
    public List<ClassResponse> list() {
        ClassCatalog catalog = catalogLoader.load();
        return catalog.all().stream().filter(this::visible).map(c -> toResponse(catalog, c, false)).toList();
    }

    /**
     * 클래스 하나를 조회한다.
     *
     * @param code 클래스 코드
     * @return 클래스와 항목
     */
    @Transactional(readOnly = true)
    public ClassResponse get(String code) {
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(code);
        if (!visible(ciClass)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        return toResponse(catalog, ciClass);
    }

    /**
     * 클래스를 등록한다.
     *
     * @param request 내용
     * @return 등록한 클래스
     */
    @Transactional
    public ClassResponse create(ClassRequest request) {
        return create(request, false);
    }

    /**
     * 시스템 클래스 여부를 정해 등록한다.
     *
     * @param request 내용
     * @param system  시스템 클래스 여부. 항목에도 똑같이 적용한다
     * @return 등록한 클래스
     */
    @Transactional
    public ClassResponse create(ClassRequest request, boolean system) {
        accessGuard.require(Resources.SCHEMA, Action.CREATE);
        ClassCatalog catalog = catalogLoader.load();
        if (catalog.find(request.code()).isPresent()) {
            throw ApiException.invalid("code", "이미 사용 중인 코드입니다.");
        }
        CiClass parent = parent(catalog, request.parentCode());
        CiClass ciClass = toClass(Ids.next(), request, parent == null ? null : parent.id(), system);
        classMapper.insert(ciClass, currentUserProvider.require().id());
        saveFields(catalog, ciClass, List.of(), request.fields(), system);
        auditService.record(AuditEvent.CREATE, true, TARGET, ciClass.id(), ciClass.code());
        return reload(ciClass.code());
    }

    /**
     * 클래스를 수정한다. 보내지 않은 항목은 삭제한다.
     *
     * @param code    클래스 코드
     * @param request 내용
     * @return 수정한 클래스
     */
    @Transactional
    public ClassResponse update(String code, ClassRequest request) {
        accessGuard.require(Resources.SCHEMA, Action.UPDATE);
        ClassCatalog catalog = catalogLoader.load();
        CiClass current = catalog.require(code);
        CiClass parent = catalog.byId(current.parentId());
        requireSame("code", code, request.code());
        requireSame("parentCode", parent == null ? null : parent.code(), blankToNull(request.parentCode()));
        CiClass changed = toClass(current.id(), request, current.parentId(), current.system());
        if (changed.abstractClass() && !current.abstractClass() && classMapper.countObjects(current.id()) > 0) {
            throw ApiException.invalid("abstractClass", "객체가 있는 개체유형은 추상 개체유형으로 바꿀 수 없습니다.");
        }
        // 버전을 먼저 올려 같은 클래스를 동시에 고치는 요청을 막는다.
        if (classMapper.update(changed, currentUserProvider.require().id()) == 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT);
        }
        List<ClassField> ownFields = catalog.fields(current).stream()
                .filter(field -> field.classId().equals(current.id())).toList();
        saveFields(catalog, changed, ownFields, request.fields(), false);
        auditService.record(AuditEvent.UPDATE, true, TARGET, current.id(), code);
        return reload(code);
    }

    /**
     * 클래스를 삭제한다.
     *
     * @param code    클래스 코드
     * @param version 조회할 때 받은 수정 횟수
     */
    @Transactional
    public void delete(String code, int version) {
        accessGuard.require(Resources.SCHEMA, Action.DELETE);
        ClassCatalog catalog = catalogLoader.load();
        CiClass ciClass = catalog.require(code);
        if (ciClass.system()) {
            throw ApiException.conflict("시스템 개체유형은 삭제할 수 없습니다.");
        }
        if (catalog.withDescendants(ciClass).size() > 1) {
            throw ApiException.conflict("하위 개체유형이 있어 삭제할 수 없습니다.");
        }
        if (classMapper.countObjects(ciClass.id()) > 0) {
            throw ApiException.conflict("객체가 있어 삭제할 수 없습니다.");
        }
        if (classMapper.countReferencingAttributes(ciClass.id()) > 0) {
            throw ApiException.conflict("이 개체유형을 참조하는 속성이 있어 삭제할 수 없습니다.");
        }
        catalog.fields(ciClass).stream().filter(field -> field.classId().equals(ciClass.id()))
                .forEach(field -> grantMapper.deleteByResource(Resources.ofField(field.id())));
        classMapper.deleteFieldsOf(ciClass.id());
        if (classMapper.delete(ciClass.id(), version) == 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT);
        }
        grantMapper.deleteByResource(Resources.ofClass(code));
        auditService.record(AuditEvent.DELETE, true, TARGET, ciClass.id(), code);
    }

    private boolean visible(CiClass ciClass) {
        return accessGuard.can(ciClass, Action.READ)
                || currentUserProvider.require().permissions().allows(Resources.SCHEMA, Action.READ);
    }

    private ClassResponse reload(String code) {
        ClassCatalog catalog = catalogLoader.load();
        return toResponse(catalog, catalog.require(code));
    }

    /** 볼 수 없는 항목은 이름도 알리지 않는다. 클래스를 관리하는 사람은 하나씩 조회할 때 모두 본다. */
    private ClassResponse toResponse(ClassCatalog catalog, CiClass ciClass) {
        return toResponse(catalog, ciClass,
                currentUserProvider.require().permissions().allows(Resources.SCHEMA, Action.READ));
    }

    private ClassResponse toResponse(ClassCatalog catalog, CiClass ciClass, boolean manager) {
        CiClass parent = catalog.byId(ciClass.parentId());
        return new ClassResponse(ciClass, parent == null ? null : parent.code(),
                catalog.fields(ciClass).stream().filter(field -> manager || accessGuard.can(field, Action.READ))
                        .toList());
    }

    private static CiClass parent(ClassCatalog catalog, String parentCode) {
        if (blankToNull(parentCode) == null) {
            return null;
        }
        CiClass parent = catalog.find(parentCode)
                .orElseThrow(() -> ApiException.invalid("parentCode", "상위 개체유형을 찾을 수 없습니다."));
        if (parent.system()) {
            throw ApiException.invalid("parentCode", "시스템 개체유형은 상속할 수 없습니다.");
        }
        return parent;
    }

    private static CiClass toClass(String id, ClassRequest request, String parentId, boolean system) {
        return new CiClass(id, request.code(), request.name().strip(), request.description(), request.icon(),
                parentId, request.abstractClass(), system, request.sortOrder(),
                request.readAudited(), request.version(), null);
    }

    private void saveFields(ClassCatalog catalog, CiClass owner, List<ClassField> currentFields,
            List<FieldRequest> requests, boolean system) {
        Map<String, ClassField> remaining = currentFields.stream()
                .collect(Collectors.toMap(ClassField::id, Function.identity()));
        List<ClassField> changedFields = new ArrayList<>();
        for (int i = 0; i < requests.size(); i++) {
            FieldRequest request = requests.get(i);
            ClassField current = request.id() == null ? null : remaining.remove(request.id());
            if (request.id() != null && current == null) {
                throw ApiException.invalid(path(i), "항목을 찾을 수 없습니다. 새로 고친 뒤 다시 시도해 주세요.");
            }
            changedFields.add(toField(owner, i, request, current, system));
        }
        checkInheritance(catalog, owner, changedFields);
        // 삭제한 항목의 코드를 새 항목이 바로 쓸 수 있도록 먼저 지운다.
        remaining.values().forEach(this::deleteField);
        for (int i = 0; i < changedFields.size(); i++) {
            saveField(changedFields.get(i), requests.get(i).id() == null ? null : currentFields, path(i));
        }
    }

    private ClassField toField(CiClass owner, int index, FieldRequest request, ClassField current, boolean system) {
        Attribute attribute = attributeMapper.findById(request.attributeId())
                .orElseThrow(() -> ApiException.invalid(path(index), "속성을 선택해 주세요."));
        ClassField field = new ClassField(current == null ? Ids.next() : current.id(), owner.id(), owner.code(),
                request.code(), request.name().strip(), request.title(), request.required(), request.unique(),
                request.multiple(), request.searchable(), request.listed(), request.restricted(),
                current == null ? system : current.system(), index, attribute.id(), attribute.name(),
                attribute.dataType(), attribute.refClassCode(), attribute.codeGroup(), attribute.maxLength(),
                attribute.minValue(), attribute.maxValue(), attribute.pattern());
        checkRules(field, path(index));
        if (field.restricted() && owner.system() && !owner.code().equals(USER)) {
            throw ApiException.invalid(path(index), "시스템 개체유형에서는 사용자의 항목만 제한할 수 있습니다.");
        }
        if (current != null) {
            checkChange(current, field, path(index));
        }
        return field;
    }

    private static void checkRules(ClassField field, String path) {
        if (field.title() && (field.dataType() != DataType.TEXT || !field.required() || field.multiple())) {
            throw ApiException.invalid(path, "대표 항목은 한 줄 텍스트 속성의 필수 단일 값이어야 합니다.");
        }
        if (field.unique() && (!field.dataType().supportsUnique() || field.multiple())) {
            throw ApiException.invalid(path, "중복 금지는 한 줄 텍스트, 숫자, 날짜, 일시의 단일 값에만 쓸 수 있습니다.");
        }
        if (field.searchable() && !field.dataType().supportsSearch()) {
            throw ApiException.invalid(path, "검색은 한 줄 텍스트와 서식 있는 텍스트 속성에만 쓸 수 있습니다.");
        }
        if (field.restricted() && (field.title() || field.required())) {
            throw ApiException.invalid(path, "대표 항목과 필수 항목은 제한할 수 없습니다. 권한이 없는 사람이 등록하지 못하게 됩니다.");
        }
    }

    private void checkChange(ClassField current, ClassField changed, String path) {
        // 클래스를 고칠 권한만으로 제한한 값을 볼 수 있으면 안 된다.
        if (!changed.restricted() && !accessGuard.can(current, Action.READ)) {
            throw ApiException.invalid(path, "볼 권한이 없는 항목의 제한은 풀 수 없습니다.");
        }
        requireSame(path, current.attributeId(), changed.attributeId());
        requireSame(path, current.code(), changed.code());
        if (current.system() && (current.title() != changed.title() || current.unique() != changed.unique()
                || current.required() != changed.required() || current.multiple() != changed.multiple())) {
            throw ApiException.invalid(path, "시스템 항목은 이름, 순서, 검색, 목록 표시만 바꿀 수 있습니다.");
        }
        if (current.title() != changed.title() && classMapper.countValues(current.id()) > 0) {
            throw ApiException.invalid(path, "값이 있는 항목은 대표 항목 여부를 바꿀 수 없습니다.");
        }
        if (current.multiple() && !changed.multiple() && classMapper.countExtraValues(current.id()) > 0) {
            throw ApiException.invalid(path, "값이 여러 개인 객체가 있어 단일 값으로 바꿀 수 없습니다.");
        }
    }

    /** 상위와 하위 클래스를 통틀어 코드가 겹치지 않고 대표 항목이 하나인지 확인한다. */
    private static void checkInheritance(ClassCatalog catalog, CiClass owner, List<ClassField> changedFields) {
        CiClass parent = catalog.byId(owner.parentId());
        List<ClassField> inherited = parent == null ? List.of() : catalog.fields(parent);
        List<ClassField> all = new ArrayList<>(inherited);
        all.addAll(changedFields);
        Set<String> codes = new HashSet<>();
        for (ClassField field : all) {
            if (!codes.add(field.code())) {
                throw ApiException.invalid("fields", "항목 코드가 겹칩니다: " + field.code());
            }
        }
        if (all.stream().filter(ClassField::title).count() != 1) {
            throw ApiException.invalid("fields", "물려받은 것을 포함해 대표 항목이 하나 있어야 합니다.");
        }
        catalog.find(owner.code()).map(catalog::withDescendants).orElse(List.of()).stream()
                .filter(descendant -> !descendant.id().equals(owner.id()))
                .flatMap(descendant -> catalog.fields(descendant).stream())
                .filter(field -> !field.classId().equals(owner.id()))
                .filter(field -> changedFields.stream().anyMatch(changed -> changed.code().equals(field.code())))
                .findFirst()
                .ifPresent(field -> {
                    throw ApiException.invalid("fields",
                            "하위 개체유형 " + field.classCode() + "에 같은 코드가 있습니다: " + field.code());
                });
    }

    private void deleteField(ClassField field) {
        if (field.system()) {
            throw ApiException.invalid("fields", "시스템 항목은 삭제할 수 없습니다: " + field.name());
        }
        if (classMapper.countValues(field.id()) > 0) {
            throw ApiException.invalid("fields", "값이 있는 항목은 삭제할 수 없습니다: " + field.name());
        }
        uniqueValueIndex.clear(field.id());
        classMapper.deleteField(field.id());
        grantMapper.deleteByResource(Resources.ofField(field.id()));
    }

    private void saveField(ClassField field, List<ClassField> currentFields, String path) {
        if (currentFields == null) {
            classMapper.insertField(field);
            return;
        }
        classMapper.updateField(field);
        if (!field.restricted()) {
            grantMapper.deleteByResource(Resources.ofField(field.id()));
        }
        boolean wasUnique = currentFields.stream()
                .anyMatch(current -> current.id().equals(field.id()) && current.unique());
        if (wasUnique && !field.unique()) {
            uniqueValueIndex.clear(field.id());
        } else if (!wasUnique && field.unique() && !uniqueValueIndex.rebuild(field)) {
            throw ApiException.invalid(path, "이미 겹치는 값이 있어 중복 금지로 바꿀 수 없습니다.");
        }
    }

    private static String path(int index) {
        return "fields[" + index + "]";
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }

    private static void requireSame(String field, Object current, Object changed) {
        if (!Objects.equals(current, changed)) {
            throw ApiException.invalid(field, "만든 뒤에는 코드, 속성, 상위 개체유형을 바꿀 수 없습니다.");
        }
    }
}
