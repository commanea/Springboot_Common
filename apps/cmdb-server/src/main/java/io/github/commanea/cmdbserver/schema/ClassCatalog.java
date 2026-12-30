package io.github.commanea.cmdbserver.schema;

import io.github.commanea.cmdbserver.common.error.ApiException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** 한 시점의 모든 클래스와 항목. 상속 관계를 계산한다. */
public final class ClassCatalog {

    private final Map<String, CiClass> byId = new LinkedHashMap<>();
    private final Map<String, CiClass> byCode = new HashMap<>();
    private final Map<String, List<ClassField>> ownFields;

    /**
     * 만든다.
     *
     * @param classes 모든 클래스
     * @param fields  모든 항목
     */
    public ClassCatalog(List<CiClass> classes, List<ClassField> fields) {
        for (CiClass ciClass : classes) {
            byId.put(ciClass.id(), ciClass);
            byCode.put(ciClass.code(), ciClass);
        }
        ownFields = fields.stream().collect(Collectors.groupingBy(ClassField::classId));
    }

    /**
     * 모든 클래스를 돌려준다.
     *
     * @return 모든 클래스
     */
    public Collection<CiClass> all() {
        return byId.values();
    }

    /**
     * 코드로 찾는다.
     *
     * @param code 클래스 코드
     * @return 클래스
     */
    public Optional<CiClass> find(String code) {
        return Optional.ofNullable(byCode.get(code));
    }

    /**
     * 코드로 찾는다.
     *
     * @param code 클래스 코드
     * @return 클래스
     * @throws ApiException 없는 경우
     */
    public CiClass require(String code) {
        return find(code).orElseThrow(ApiException::notFound);
    }

    /**
     * ID로 찾는다.
     *
     * @param id 클래스 ID
     * @return 클래스
     */
    public CiClass byId(String id) {
        return byId.get(id);
    }

    /**
     * 상위 클래스부터 자신까지 순서대로 돌려준다.
     *
     * @param ciClass 클래스
     * @return 최상위 클래스가 처음인 목록
     */
    public List<CiClass> lineage(CiClass ciClass) {
        List<CiClass> lineage = new ArrayList<>();
        for (CiClass current = ciClass; current != null; current = byId.get(current.parentId())) {
            lineage.add(0, current);
        }
        return lineage;
    }

    /**
     * 물려받은 것을 포함한 모든 항목을 돌려준다.
     *
     * @param ciClass 클래스
     * @return 상위 클래스의 항목이 먼저 오는 목록
     */
    public List<ClassField> fields(CiClass ciClass) {
        return lineage(ciClass).stream()
                .flatMap(owner -> ownFields.getOrDefault(owner.id(), List.of()).stream()
                        .sorted(Comparator.comparingInt(ClassField::sortOrder)))
                .toList();
    }

    /**
     * 클래스가 다른 클래스이거나 그 하위인지 확인한다.
     *
     * @param ciClass      확인할 클래스
     * @param ancestorCode 상위 클래스의 코드
     * @return 그렇다면 {@code true}
     */
    public boolean isA(CiClass ciClass, String ancestorCode) {
        return lineage(ciClass).stream().anyMatch(owner -> owner.code().equals(ancestorCode));
    }

    /**
     * 자신과 모든 하위 클래스를 돌려준다.
     *
     * @param ciClass 클래스
     * @return 자신을 포함한 목록
     */
    public List<CiClass> withDescendants(CiClass ciClass) {
        return byId.values().stream().filter(candidate -> isA(candidate, ciClass.code())).toList();
    }

    /**
     * 조회를 감사 기록에 남길 클래스인지 확인한다. 상위 클래스에서 켜면 하위 클래스에도 적용된다.
     *
     * @param ciClass 클래스
     * @return 남겨야 하면 {@code true}
     */
    public boolean isReadAudited(CiClass ciClass) {
        return lineage(ciClass).stream().anyMatch(CiClass::readAudited);
    }
}
