package io.github.commanea.cmdbserver.schema;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.access.Resources;
import io.github.commanea.cmdbserver.audit.AuditEvent;
import io.github.commanea.cmdbserver.audit.AuditService;
import io.github.commanea.cmdbserver.common.Ids;
import io.github.commanea.cmdbserver.common.LikePattern;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.common.web.PageRequest;
import io.github.commanea.cmdbserver.common.web.PageResponse;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 속성을 관리한다. */
@Service
public class AttributeService {

    private static final String TARGET = "Attribute";
    private static final int TEXT_LIMIT = 1000;
    private static final int TEXT_DEFAULT = 200;
    private static final int LONG_TEXT_LIMIT = 100_000;
    private static final int LONG_TEXT_DEFAULT = 10_000;

    private final AttributeMapper attributeMapper;
    private final ClassCatalogLoader catalogLoader;
    private final AccessGuard accessGuard;
    private final CurrentUserProvider currentUserProvider;
    private final AuditService auditService;

    AttributeService(AttributeMapper attributeMapper, ClassCatalogLoader catalogLoader, AccessGuard accessGuard,
            CurrentUserProvider currentUserProvider, AuditService auditService) {
        this.attributeMapper = attributeMapper;
        this.catalogLoader = catalogLoader;
        this.accessGuard = accessGuard;
        this.currentUserProvider = currentUserProvider;
        this.auditService = auditService;
    }

    /**
     * 속성을 찾는다.
     *
     * @param keyword  코드나 이름에 들어 있는 글자
     * @param dataType 자료형. 모두 찾으려면 {@code null}
     * @param page     페이지 조건
     * @return 한 페이지
     */
    @Transactional(readOnly = true)
    public PageResponse<Attribute> search(String keyword, DataType dataType, PageRequest page) {
        accessGuard.require(Resources.SCHEMA, Action.READ);
        String pattern = LikePattern.contains(keyword);
        List<Attribute> items = attributeMapper.search(pattern, dataType, page.offset(), page.size());
        return PageResponse.of(items, attributeMapper.count(pattern, dataType), page);
    }

    /**
     * 속성 하나를 조회한다.
     *
     * @param id 속성 ID
     * @return 속성
     */
    @Transactional(readOnly = true)
    public Attribute get(String id) {
        accessGuard.require(Resources.SCHEMA, Action.READ);
        return find(id);
    }

    /**
     * 코드로 속성을 찾는다.
     *
     * @param code 속성 코드
     * @return 속성
     */
    @Transactional(readOnly = true)
    public Optional<Attribute> findByCode(String code) {
        accessGuard.require(Resources.SCHEMA, Action.READ);
        return attributeMapper.findByCode(code);
    }

    /**
     * 속성을 등록한다.
     *
     * @param request 내용
     * @return 등록한 속성
     */
    @Transactional
    public Attribute create(AttributeRequest request) {
        return create(request, false);
    }

    /**
     * 시스템 속성 여부를 정해 등록한다.
     *
     * @param request 내용
     * @param system  시스템 속성 여부
     * @return 등록한 속성
     */
    @Transactional
    public Attribute create(AttributeRequest request, boolean system) {
        accessGuard.require(Resources.SCHEMA, Action.CREATE);
        if (attributeMapper.findByCode(request.code()).isPresent()) {
            throw ApiException.invalid("code", "이미 사용 중인 코드입니다.");
        }
        Attribute attribute = toAttribute(Ids.next(), request, system);
        attributeMapper.insert(attribute, actorId());
        auditService.record(AuditEvent.CREATE, true, TARGET, attribute.id(), attribute.code());
        return find(attribute.id());
    }

    /**
     * 속성을 수정한다.
     *
     * @param id      속성 ID
     * @param request 내용
     * @return 수정한 속성
     */
    @Transactional
    public Attribute update(String id, AttributeRequest request) {
        accessGuard.require(Resources.SCHEMA, Action.UPDATE);
        Attribute current = find(id);
        Attribute changed = toAttribute(id, request, current.system());
        requireSame("code", current.code(), changed.code());
        requireSame("dataType", current.dataType(), changed.dataType());
        requireSame("refClassCode", current.refClassId(), changed.refClassId());
        requireSame("codeGroup", current.codeGroup(), changed.codeGroup());
        if (attributeMapper.update(changed, actorId()) == 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT);
        }
        auditService.record(AuditEvent.UPDATE, true, TARGET, id, current.code());
        return find(id);
    }

    /**
     * 속성을 삭제한다.
     *
     * @param id      속성 ID
     * @param version 조회할 때 받은 수정 횟수
     */
    @Transactional
    public void delete(String id, int version) {
        accessGuard.require(Resources.SCHEMA, Action.DELETE);
        Attribute attribute = find(id);
        if (attribute.system()) {
            throw ApiException.conflict("시스템 속성은 삭제할 수 없습니다.");
        }
        if (attributeMapper.countUses(id) > 0) {
            throw ApiException.conflict("개체유형에서 사용 중인 속성은 삭제할 수 없습니다.");
        }
        if (attributeMapper.delete(id, version) == 0) {
            throw new ApiException(ErrorCode.VERSION_CONFLICT);
        }
        auditService.record(AuditEvent.DELETE, true, TARGET, id, attribute.code());
    }

    /**
     * 코드 그룹을 쓰는 속성이 있는지 확인한다.
     *
     * @param codeGroup 코드 그룹
     * @return 있으면 {@code true}
     */
    @Transactional(readOnly = true)
    public boolean isCodeGroupUsed(String codeGroup) {
        return attributeMapper.countByCodeGroup(codeGroup) > 0;
    }

    private Attribute find(String id) {
        return attributeMapper.findById(id).orElseThrow(ApiException::notFound);
    }

    private String actorId() {
        return currentUserProvider.require().id();
    }

    /** 자료형에 맞지 않는 제약은 버리고 필요한 제약은 검사한다. */
    private Attribute toAttribute(String id, AttributeRequest request, boolean system) {
        DataType type = request.dataType();
        boolean number = type == DataType.NUMBER;
        if (number && request.minValue() != null && request.maxValue() != null
                && request.minValue().compareTo(request.maxValue()) > 0) {
            throw ApiException.invalid("maxValue", "최솟값보다 크거나 같아야 합니다.");
        }
        return new Attribute(id, request.code(), request.name().strip(), request.description(), type,
                refClassId(request), refClassCode(request), codeGroup(request), maxLength(request),
                number ? request.minValue() : null, number ? request.maxValue() : null,
                type == DataType.TEXT ? pattern(request.pattern()) : null, system, request.version(), null);
    }

    private static String refClassCode(AttributeRequest request) {
        return request.dataType() == DataType.CLASS ? request.refClassCode() : null;
    }

    private String refClassId(AttributeRequest request) {
        if (request.dataType() != DataType.CLASS) {
            return null;
        }
        return catalogLoader.load().find(request.refClassCode()).map(CiClass::id)
                .orElseThrow(() -> ApiException.invalid("refClassCode", "참조할 개체유형을 선택해 주세요."));
    }

    private static String codeGroup(AttributeRequest request) {
        if (request.dataType() != DataType.CODE) {
            return null;
        }
        if (request.codeGroup() == null || !request.codeGroup().matches("[A-Za-z0-9_]{1,50}")) {
            throw ApiException.invalid("codeGroup", "코드 그룹을 선택해 주세요.");
        }
        return request.codeGroup();
    }

    private static Integer maxLength(AttributeRequest request) {
        return switch (request.dataType()) {
            case TEXT -> limit(request.maxLength(), TEXT_DEFAULT, TEXT_LIMIT);
            case LONG_TEXT, RICH_TEXT -> limit(request.maxLength(), LONG_TEXT_DEFAULT, LONG_TEXT_LIMIT);
            default -> null;
        };
    }

    private static int limit(Integer value, int defaultValue, int limit) {
        if (value != null && value > limit) {
            throw ApiException.invalid("maxLength", limit + "자까지 정할 수 있습니다.");
        }
        return value == null ? defaultValue : value;
    }

    private static String pattern(String pattern) {
        if (pattern == null || pattern.isBlank()) {
            return null;
        }
        try {
            return Pattern.compile(pattern).pattern();
        } catch (PatternSyntaxException e) {
            throw ApiException.invalid("pattern", "정규식의 문법이 틀렸습니다.");
        }
    }

    private static void requireSame(String field, Object current, Object changed) {
        if (!Objects.equals(current, changed)) {
            throw ApiException.invalid(field, "만든 뒤에는 바꿀 수 없습니다.");
        }
    }
}
