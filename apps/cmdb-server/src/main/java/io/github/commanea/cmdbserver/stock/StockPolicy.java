package io.github.commanea.cmdbserver.stock;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.object.ChangeType;
import io.github.commanea.cmdbserver.object.ObjectStore;
import io.github.commanea.cmdbserver.object.ObjectView;
import io.github.commanea.cmdbserver.object.policy.ObjectChange;
import io.github.commanea.cmdbserver.object.policy.ObjectPolicy;
import io.github.commanea.cmdbserver.object.value.StoredValue;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import tools.jackson.databind.node.DecimalNode;

/**
 * 입출고 이력을 등록하면 아이템의 재고 수량을 바꾼다.
 *
 * <p>이미 등록한 이력은 재고에 반영되었으므로 아이템, 종류, 수량을 바꾸거나 지우지 못하게 한다. 잘못 등록했으면 재고 조정을 새로
 * 등록한다. 아이템관리의 항목을 지우거나 이름을 바꾼 클래스에는 적용하지 않는다.
 */
@Component
class StockPolicy implements ObjectPolicy {

    private static final String MOVEMENT = "StockMovement";
    private static final String ITEM = "item";
    private static final String KIND = "kind";
    private static final String QUANTITY = "quantity";
    private static final String STOCK = "stock";

    /** {@link ObjectStore}가 모든 규칙을 받으므로 만들 때가 아니라 쓸 때 꺼낸다. */
    private final ObjectProvider<ObjectStore> objectStore;

    StockPolicy(ObjectProvider<ObjectStore> objectStore) {
        this.objectStore = objectStore;
    }

    @Override
    public boolean supports(ObjectChange change) {
        ClassCatalog catalog = change.catalog();
        return catalog.isA(change.ciClass(), MOVEMENT)
                && codes(catalog, change.ciClass()).containsAll(Set.of(ITEM, KIND, QUANTITY));
    }

    @Override
    public void before(ObjectChange change) {
        if (change.type() == ChangeType.DELETE) {
            throw ApiException.conflict("재고에 반영한 이력은 삭제할 수 없습니다. 재고 조정을 새로 등록해 주세요.");
        }
        if (change.type() == ChangeType.UPDATE && !movementOf(change.before()).equals(movementOf(change.after()))) {
            throw ApiException.conflict(
                    "재고에 반영한 이력의 아이템, 종류, 수량은 바꿀 수 없습니다. 재고 조정을 새로 등록해 주세요.");
        }
        if (change.type() == ChangeType.CREATE) {
            changeStock(change);
        }
    }

    /**
     * 이력을 저장하기 전에 아이템을 고친다. 이력을 먼저 넣으면 외래 키가 아이템을 공유로 잠가, 동시에 등록한 요청끼리 서로를
     * 기다리는 교착이 생긴다. 이력을 저장하지 못하면 재고도 함께 되돌아간다.
     */
    private void changeStock(ObjectChange change) {
        Movement movement = movementOf(change.after());
        ObjectStore store = objectStore.getObject();
        if (movement.quantity() == null || movement.item().isEmpty() || movement.kind().isEmpty()
                || !codes(change.catalog(), store.classOf(movement.item().get(0))).contains(STOCK)) {
            return;
        }
        StockEffect.of(String.valueOf(store.get(movement.kind().get(0)).values().get("codeValue")))
                .ifPresent(effect -> store.modify(movement.item().get(0),
                        item -> Map.of(STOCK, DecimalNode.valueOf(changed(effect, item, movement.quantity())))));
    }

    private static BigDecimal changed(StockEffect effect, ObjectView item, BigDecimal quantity) {
        BigDecimal current = item.values().get(STOCK) instanceof BigDecimal stock ? stock : BigDecimal.ZERO;
        BigDecimal result = effect.apply(current, quantity);
        if (result.signum() < 0) {
            throw ApiException.invalid(QUANTITY,
                    "재고가 부족합니다. 지금 재고는 " + current.stripTrailingZeros().toPlainString() + "입니다.");
        }
        return result;
    }

    private static Set<String> codes(ClassCatalog catalog, CiClass ciClass) {
        return catalog.fields(ciClass).stream().map(ClassField::code).collect(Collectors.toSet());
    }

    private static Movement movementOf(Map<String, List<StoredValue>> values) {
        BigDecimal quantity = values.getOrDefault(QUANTITY, List.of()).stream().map(StoredValue::numberValue)
                .findFirst().map(BigDecimal::stripTrailingZeros).orElse(null);
        return new Movement(ObjectChange.references(values, ITEM), ObjectChange.references(values, KIND), quantity);
    }

    /** 재고를 정하는 값. 소수의 자릿수가 달라도 같은 수량이면 같다. */
    private record Movement(List<String> item, List<String> kind, BigDecimal quantity) {
    }
}
