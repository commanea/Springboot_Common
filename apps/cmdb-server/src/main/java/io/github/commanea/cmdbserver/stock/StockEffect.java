package io.github.commanea.cmdbserver.stock;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.BinaryOperator;

/** 입출고 종류가 재고를 바꾸는 방법. 이름은 공통 코드 {@code STOCK_MOVE}의 값과 같다. */
enum StockEffect {

    /** 입고. 더한다. */
    IN(BigDecimal::add),
    /** 출고. 뺀다. */
    OUT(BigDecimal::subtract),
    /** 반품. 나갔던 것이 돌아왔으므로 더한다. */
    RETURN(BigDecimal::add),
    /** 재고 조정. 세어 본 수량으로 바꾼다. */
    ADJUST((stock, quantity) -> quantity);

    private final BinaryOperator<BigDecimal> operator;

    StockEffect(BinaryOperator<BigDecimal> operator) {
        this.operator = operator;
    }

    /**
     * 바뀐 재고를 계산한다.
     *
     * @param stock    지금 재고
     * @param quantity 입출고 수량
     * @return 바뀐 재고
     */
    BigDecimal apply(BigDecimal stock, BigDecimal quantity) {
        return operator.apply(stock, quantity);
    }

    /**
     * 공통 코드의 값으로 찾는다.
     *
     * @param code 코드 값
     * @return 방법. 사용자가 더한 종류이면 비어 있다
     */
    static Optional<StockEffect> of(String code) {
        return Arrays.stream(values()).filter(effect -> effect.name().equals(code)).findFirst();
    }
}
