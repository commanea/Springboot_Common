package io.github.commanea.cmdbserver.dashboard;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import java.util.Set;

/**
 * 대상 클래스와 항목을 확인한 위젯의 설정.
 *
 * @param view   모양
 * @param target 대상 클래스
 * @param group  나눌 항목. 없으면 {@code null}
 * @param sum    합계를 낼 항목. 없으면 {@code null}
 */
record Widget(View view, CiClass target, ClassField group, ClassField sum) {

    /** 위젯 클래스의 코드. */
    static final String CLASS_CODE = "Widget";

    private static final Set<DataType> GROUPABLE = Set.of(DataType.TEXT, DataType.BOOLEAN, DataType.CODE,
            DataType.CLASS);

    /** 위젯의 모양. */
    enum View {
        /** 수나 합계 하나. */
        NUMBER,
        /** 값마다 나눈 막대. */
        BAR,
        /** 최근에 고친 객체. */
        RECENT
    }

    /**
     * 저장된 글자를 확인해 만든다.
     *
     * @param catalog    모든 클래스
     * @param view       모양
     * @param target     대상 클래스의 코드
     * @param groupField 나눌 항목의 코드
     * @param sumField   합계 항목의 코드
     * @return 위젯
     * @throws ApiException 클래스나 항목이 없거나 쓸 수 없는 자료형인 경우
     */
    static Widget of(ClassCatalog catalog, String view, String target, String groupField, String sumField) {
        CiClass ciClass = catalog.find(target)
                .orElseThrow(() -> ApiException.invalid("target", "클래스를 찾을 수 없습니다."));
        ClassField group = field(catalog, ciClass, groupField, "groupField", GROUPABLE,
                "짧은 글, 예/아니오, 공통 코드, 클래스 자료형의 단일 값 항목을 골라 주세요.");
        ClassField sum = field(catalog, ciClass, sumField, "sumField", Set.of(DataType.NUMBER),
                "숫자 자료형의 단일 값 항목을 골라 주세요.");
        return new Widget(View.valueOf(view), ciClass, group, sum);
    }

    private static ClassField field(ClassCatalog catalog, CiClass target, String code, String parameter,
            Set<DataType> types, String message) {
        if (code == null) {
            return null;
        }
        return catalog.fields(target).stream()
                .filter(field -> field.code().equals(code) && !field.multiple() && types.contains(field.dataType()))
                .findFirst().orElseThrow(() -> ApiException.invalid(parameter, message));
    }
}
