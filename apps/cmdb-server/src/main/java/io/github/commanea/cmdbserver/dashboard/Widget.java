package io.github.commanea.cmdbserver.dashboard;

import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.PermissionSet;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

/**
 * 대상 클래스와 항목을 확인한 위젯의 설정.
 *
 * @param view   모양
 * @param target 대상 클래스
 * @param group  나눌 항목. 없으면 {@code null}
 * @param sum    합계를 낼 항목. 없으면 {@code null}
 * @param watch  살필 항목. 날짜나 기준을 살피는 모양에만 있다
 * @param limit  살필 항목과 견줄 기준 항목. {@link View#SHORTAGE}에만 있다
 * @param days   며칠 전부터 보일지. {@link View#DUE}에만 쓴다
 */
record Widget(View view, CiClass target, ClassField group, ClassField sum, ClassField watch, ClassField limit,
        int days) {

    /** 위젯 클래스의 코드. */
    static final String CLASS_CODE = "Widget";

    private static final Set<DataType> GROUPABLE = Set.of(DataType.TEXT, DataType.BOOLEAN, DataType.CODE,
            DataType.CLASS);
    private static final Set<DataType> NUMBER = Set.of(DataType.NUMBER);
    private static final Set<DataType> TIME = Set.of(DataType.DATE, DataType.DATETIME);

    /** 위젯의 모양. */
    enum View {
        /** 수나 합계 하나. */
        NUMBER,
        /** 값마다 나눈 막대. */
        BAR,
        /** 최근에 고친 객체. */
        RECENT,
        /** 날짜가 다가오는 객체. */
        DUE,
        /** 값이 기준 항목의 값 이하인 객체. */
        SHORTAGE;

        /**
         * 조건에 맞는 객체를 찾아 알리는 모양인지 확인한다.
         *
         * @return 알림이면 {@code true}
         */
        boolean isAlert() {
            return this == DUE || this == SHORTAGE;
        }
    }

    /**
     * 저장된 값을 확인해 만든다.
     *
     * @param catalog 모든 클래스
     * @param values  위젯 항목의 코드로 값을 글자로 찾는 함수. 값이 없으면 {@code null}을 돌려준다
     * @return 위젯
     * @throws ApiException 클래스나 항목이 없거나 쓸 수 없는 자료형인 경우
     */
    static Widget of(ClassCatalog catalog, UnaryOperator<String> values) {
        CiClass target = catalog.find(values.apply("target"))
                .orElseThrow(() -> ApiException.invalid("target", "개체유형을 찾을 수 없습니다."));
        View view = View.valueOf(values.apply("view"));
        ClassField group = field(catalog, target, values, "groupField", GROUPABLE,
                "한 줄 텍스트, 예/아니오, 공통 코드, 개체유형 자료형의 단일 값 항목을 골라 주세요.");
        ClassField sum = field(catalog, target, values, "sumField", NUMBER, "숫자 자료형의 단일 값 항목을 골라 주세요.");
        ClassField watch = null;
        ClassField limit = null;
        String days = values.apply("days");
        if (view.isAlert()) {
            watch = field(catalog, target, values, "watchField", view == View.DUE ? TIME : NUMBER,
                    view == View.DUE ? "날짜나 일시 자료형의 단일 값 항목을 골라 주세요."
                            : "숫자 자료형의 단일 값 항목을 골라 주세요.");
            require("watchField", watch, "살필 항목을 골라 주세요.");
        }
        if (view == View.SHORTAGE) {
            limit = field(catalog, target, values, "limitField", NUMBER, "숫자 자료형의 단일 값 항목을 골라 주세요.");
            require("limitField", limit, "기준 항목을 골라 주세요.");
        }
        if (view == View.DUE) {
            require("days", days, "며칠 전부터 알릴지 적어 주세요.");
        }
        return new Widget(view, target, group, sum, watch, limit, days == null ? 0 : new BigDecimal(days).intValue());
    }

    /**
     * 위젯이 쓰는 항목을 모두 볼 수 있는지 확인한다.
     *
     * @param permissions 볼 사람의 권한
     * @return 볼 수 있으면 {@code true}
     */
    boolean isReadable(PermissionSet permissions) {
        return permissions.allows(target, Action.READ) && Stream.of(group, sum, watch, limit)
                .filter(Objects::nonNull).allMatch(field -> permissions.allows(field, Action.READ));
    }

    private static void require(String field, Object value, String message) {
        if (value == null) {
            throw ApiException.invalid(field, message);
        }
    }

    private static ClassField field(ClassCatalog catalog, CiClass target, UnaryOperator<String> values,
            String parameter, Set<DataType> types, String message) {
        String code = values.apply(parameter);
        if (code == null) {
            return null;
        }
        return catalog.fields(target).stream()
                .filter(field -> field.code().equals(code) && !field.multiple() && types.contains(field.dataType()))
                .findFirst().orElseThrow(() -> ApiException.invalid(parameter, message));
    }
}
