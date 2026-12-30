package io.github.commanea.cmdbserver.dashboard;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 계산한 위젯.
 *
 * @param id         위젯 ID
 * @param name       이름
 * @param view       모양
 * @param classCode  대상 클래스의 코드
 * @param className  대상 클래스의 이름
 * @param groupField 나눈 항목의 코드. 하위 클래스별이면 {@code null}
 * @param sumName    합계를 낸 항목의 이름. 객체를 세었으면 {@code null}
 * @param total      전체의 수나 합계
 * @param bars       값마다 나눈 결과
 * @param recent     최근에 고친 객체
 * @param watch      살핀 결과. 알림이 아니면 {@code null}
 */
record WidgetView(String id, String name, Widget.View view, String classCode, String className, String groupField,
        String sumName, BigDecimal total, List<Bar> bars, List<Recent> recent, Watch watch) {

    /**
     * 살핀 결과.
     *
     * @param field     살핀 항목의 코드
     * @param fieldName 살핀 항목의 이름
     * @param limitName 기준 항목의 이름. 날짜를 살폈으면 {@code null}
     * @param from      살핀 기간의 시작. 목록의 조건에 쓸 수 있는 글자이다. 기준을 살폈으면 {@code null}
     * @param until     살핀 기간의 끝. 이 값까지 들어간다
     * @param items     급한 것부터 몇 개
     */
    record Watch(String field, String fieldName, String limitName, String from, String until,
            List<WatchItem> items) {
    }

    /**
     * 조건에 맞는 객체 하나.
     *
     * @param id        객체 ID
     * @param classCode 클래스 코드
     * @param name      이름
     * @param value     살핀 항목의 값
     * @param limit     기준 항목의 값. 날짜를 살폈으면 {@code null}
     */
    record WatchItem(String id, String classCode, String name, String value, String limit) {
    }

    /**
     * 막대 하나.
     *
     * @param label 이름. 값이 없는 객체이면 {@code null}
     * @param key   목록의 조건에 쓸 값. 하위 클래스별이면 클래스 코드이다. 값이 없는 객체와 나머지는 {@code null}
     * @param rest  상위에 들지 못한 나머지인지 여부
     * @param value 수나 합계
     */
    record Bar(String label, String key, boolean rest, BigDecimal value) {
    }

    /**
     * 최근에 고친 객체 하나.
     *
     * @param id            객체 ID
     * @param classCode     클래스 코드
     * @param name          이름
     * @param updatedAt     수정 시각
     * @param updatedByName 수정한 사람
     */
    record Recent(String id, String classCode, String name, Instant updatedAt, String updatedByName) {
    }
}
