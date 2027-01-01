package io.github.commanea.cmdbserver.excel;

import io.github.commanea.cmdbserver.schema.ClassField;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 시트의 열 제목. 내보낼 때와 가져올 때 같은 규칙을 쓴다. */
final class ExcelColumns {

    /** 객체 ID. */
    static final String ID = "ID";
    /** 수정 횟수. */
    static final String VERSION = "버전";
    /** 클래스 이름. */
    static final String CLASS = "개체유형";
    /** 이름을 바꾸기 전에 내보낸 파일의 제목. 가져올 때만 {@link #CLASS}로 읽는다. */
    static final String OLD_CLASS = "클래스";

    private static final List<String> RESERVED = List.of(ID, VERSION, CLASS);

    private final List<ClassField> fields;

    /**
     * 만든다.
     *
     * @param fields 클래스의 모든 항목
     */
    ExcelColumns(List<ClassField> fields) {
        this.fields = fields;
    }

    /**
     * 항목의 제목을 정한다. 이름이 겹치면 코드를 붙인다.
     *
     * @param field 항목
     * @return 제목
     */
    String header(ClassField field) {
        boolean unique = !RESERVED.contains(field.name())
                && fields.stream().filter(other -> other.name().equals(field.name())).count() == 1;
        return unique ? field.name() : field.name() + " [" + field.code() + "]";
    }

    /**
     * 제목으로 항목을 찾을 수 있게 한다.
     *
     * @return 제목별 항목
     */
    Map<String, ClassField> byHeader() {
        Map<String, ClassField> result = new HashMap<>();
        fields.forEach(field -> result.put(header(field), field));
        return result;
    }

    /**
     * 항목 코드의 제목을 찾는다.
     *
     * @param code 항목 코드
     * @return 제목. 모르는 코드이면 {@code null}
     */
    String headerOf(String code) {
        return fields.stream().filter(field -> field.code().equals(code)).map(this::header).findFirst()
                .orElse(null);
    }
}
