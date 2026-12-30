package io.github.commanea.cmdbserver.excel;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.value.InvalidValueException;
import io.github.commanea.cmdbserver.object.value.ReferenceView;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import io.github.commanea.cmdbserver.system.NavigationService;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 참조를 {@code 이름 [중복 금지 항목의 값]}으로 바꾸고, 그 글자로 다시 객체를 찾는다. 요청 하나를 처리하는 동안만 쓴다.
 */
final class ReferenceLabels {

    private static final Pattern LABEL = Pattern.compile("(.*) \\[([^\\]]+)]", Pattern.DOTALL);
    private static final int MAX_CACHE = 10_000;

    private final ExcelReferenceMapper mapper;
    private final ClassCatalog catalog;
    private final AccessGuard accessGuard;
    private final Function<String, List<NavigationService.CodeItem>> codes;
    private final Map<String, List<NavigationService.CodeItem>> codeItems = new HashMap<>();
    private final Map<String, String> labels = new HashMap<>();
    private final Map<String, String> found = new HashMap<>();

    ReferenceLabels(ExcelReferenceMapper mapper, ClassCatalog catalog, AccessGuard accessGuard,
            Function<String, List<NavigationService.CodeItem>> codes) {
        this.mapper = mapper;
        this.catalog = catalog;
        this.accessGuard = accessGuard;
        this.codes = codes;
    }

    /**
     * 객체들이 가리키는 대상의 이름표를 한꺼번에 준비한다.
     *
     * @param objects 객체
     */
    void prepare(Collection<ObjectView> objects) {
        if (labels.size() > MAX_CACHE) {
            labels.clear();
        }
        Map<String, List<ReferenceView>> byClass = objects.stream()
                .flatMap(object -> object.values().values().stream())
                .flatMap(value -> value instanceof List<?> list ? list.stream() : Stream.of(value))
                .filter(ReferenceView.class::isInstance).map(ReferenceView.class::cast)
                .filter(reference -> !labels.containsKey(reference.id())).distinct()
                .collect(Collectors.groupingBy(ReferenceView::classCode));
        byClass.forEach((classCode, references) -> {
            references.forEach(reference -> labels.put(reference.id(), reference.name()));
            CiClass ciClass = catalog.require(classCode);
            List<String> keys = keyFields(List.of(ciClass));
            // 코드 값은 그룹마다 겹칠 수 있고 이름으로 충분하다. 볼 권한이 없으면 이름만 알려 준다.
            if (!keys.isEmpty() && accessGuard.can(ciClass, Action.READ)) {
                Map<String, String> names = references.stream()
                        .collect(Collectors.toMap(ReferenceView::id, ReferenceView::name));
                mapper.findTexts(keys, List.copyOf(names.keySet())).forEach(
                        key -> labels.put(key.objectId(), names.get(key.objectId()) + " [" + key.text() + "]"));
            }
        });
    }

    /**
     * 준비한 이름표를 돌려준다.
     *
     * @param reference 참조
     * @return 이름표
     */
    String label(ReferenceView reference) {
        return labels.getOrDefault(reference.id(), reference.name());
    }

    /**
     * 이름표나 중복 금지 항목의 값, 이름으로 객체를 찾는다.
     *
     * @param field 참조 항목
     * @param text  칸에 적힌 글
     * @return 객체 ID
     * @throws InvalidValueException 없거나 여러 개인 경우
     */
    String resolve(ClassField field, String text) {
        String cacheKey = field.id() + '\n' + text;
        String id = found.get(cacheKey);
        if (id == null) {
            id = field.dataType() == DataType.CODE ? searchCode(field, text) : search(field, text);
            found.put(cacheKey, id);
        }
        return id;
    }

    private String search(ClassField field, String text) {
        List<CiClass> classes = catalog.withDescendants(catalog.require(field.refClassCode())).stream()
                .filter(ciClass -> accessGuard.can(ciClass, Action.READ)).toList();
        if (classes.isEmpty()) {
            throw new InvalidValueException("선택할 수 없는 대상입니다: " + text);
        }
        List<String> classIds = classes.stream().map(CiClass::id).toList();
        List<String> keys = keyFields(classes);
        Matcher matcher = LABEL.matcher(text);
        return Stream.of(matcher.matches() ? Optional.of(matcher.group(2)) : Optional.<String>empty(),
                        Optional.of(text))
                .flatMap(Optional::stream).filter(key -> !keys.isEmpty())
                .map(key -> single(mapper.findByText(keys, classIds, key), text)).filter(Optional::isPresent)
                .findFirst().orElseGet(() -> single(mapper.findByName(classIds, text), text))
                .orElseThrow(() -> new InvalidValueException("찾을 수 없습니다: " + text));
    }

    /** 공통 코드는 이름이나 값으로 찾는다. */
    private String searchCode(ClassField field, String text) {
        List<String> ids = codeItems.computeIfAbsent(field.codeGroup(), codes).stream()
                .filter(code -> code.name().equals(text) || text.equals(code.value()))
                .map(NavigationService.CodeItem::id).toList();
        return single(ids, text).orElseThrow(() -> new InvalidValueException("선택할 수 없는 코드입니다: " + text));
    }

    private static Optional<String> single(List<String> ids, String text) {
        if (ids.size() > 1) {
            throw new InvalidValueException("같은 이름이 여러 개입니다. '이름 [코드]'로 적어 주세요: " + text);
        }
        return ids.stream().findFirst();
    }

    /** 대상을 구분하는 데 쓰는 항목. 클래스마다 대표 항목이 아닌 첫 번째 중복 금지 항목이다. */
    private List<String> keyFields(List<CiClass> classes) {
        Set<String> ids = classes.stream()
                .map(ciClass -> catalog.fields(ciClass).stream()
                        .filter(field -> field.unique() && !field.title() && field.dataType() == DataType.TEXT
                                && accessGuard.can(field, Action.READ))
                        .map(ClassField::id).findFirst())
                .flatMap(Optional::stream).collect(Collectors.toSet());
        return List.copyOf(ids);
    }
}
