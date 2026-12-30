package io.github.commanea.cmdbserver.excel;

import io.github.commanea.cmdbserver.object.value.FileView;
import io.github.commanea.cmdbserver.object.value.InvalidValueException;
import io.github.commanea.cmdbserver.object.value.ReferenceView;
import io.github.commanea.cmdbserver.schema.ClassField;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.CellType;

/**
 * 항목의 값과 칸에 적는 글을 서로 바꾼다. 내보낸 글과 가져온 글이 같으면 바뀌지 않은 값으로 본다.
 */
final class ExcelValues {

    /** 엑셀의 칸 하나에 넣을 수 있는 글자 수. */
    static final int MAX_LENGTH = 32_767;
    /** 칸에 다 넣지 못한 값. 가져올 때는 읽지 않는다. */
    static final String TOO_LONG = "(너무 길어 생략했습니다)";
    /** 칸에 적는 일시의 형식. */
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss")
            .withResolverStyle(ResolverStyle.STRICT);

    private static final String YES = "예";
    private static final String NO = "아니오";
    /** 엑셀이 숫자를 저장하는 정밀도. 그 아래의 오차를 없앤다. */
    private static final MathContext PRECISION = new MathContext(15);

    private final ReferenceLabels labels;
    private final ZoneId zone;

    ExcelValues(ReferenceLabels labels, ZoneId zone) {
        this.labels = labels;
        this.zone = zone;
    }

    /**
     * 객체의 값을 칸에 적을 글로 바꾼다.
     *
     * @param field 항목
     * @param value 객체 응답에 든 값. 없으면 {@code null}
     * @return 글. 값이 없으면 빈 글
     */
    String toText(ClassField field, Object value) {
        if (value == null) {
            return "";
        }
        List<?> values = value instanceof List<?> list ? list : List.of(value);
        String text = values.stream().map(item -> toSingleText(field, item)).collect(Collectors.joining("\n"))
                .replace("\r\n", "\n").strip();
        return text.length() > MAX_LENGTH ? TOO_LONG : text;
    }

    private String toSingleText(ClassField field, Object value) {
        return switch (field.dataType()) {
            case NUMBER -> ((BigDecimal) value).toPlainString();
            case BOOLEAN -> Boolean.TRUE.equals(value) ? YES : NO;
            case DATETIME -> Instant.parse((String) value).atZone(zone).format(DATE_TIME);
            case CODE, CLASS -> labels.label((ReferenceView) value);
            case FILE -> ((FileView) value).name();
            case TEXT, LONG_TEXT, RICH_TEXT, DATE -> (String) value;
        };
    }

    /**
     * 칸의 내용을 {@link #toText}와 같은 형식의 글로 바꾼다.
     *
     * @param field 항목
     * @param cell  칸. 비어 있으면 {@code null}
     * @return 글. 비어 있으면 빈 글
     */
    static String toText(ClassField field, Cell cell) {
        if (cell == null || cell.getType() == CellType.EMPTY) {
            return "";
        }
        return switch (cell.getType()) {
            case STRING -> cell.asString().replace("\r\n", "\n").strip();
            case BOOLEAN -> Boolean.TRUE.equals(cell.asBoolean()) ? YES : NO;
            case NUMBER -> switch (field.dataType()) {
                case DATE -> time(cell).toLocalDate().toString();
                case DATETIME -> time(cell).format(DATE_TIME);
                default -> plain(cell.asNumber());
            };
            default -> throw new InvalidValueException("수식이나 오류가 있는 칸은 값으로 바꿔 주세요.");
        };
    }

    /** 엑셀은 일시를 소수로 저장해 1초보다 작은 오차가 생긴다. */
    private static LocalDateTime time(Cell cell) {
        try {
            return cell.asDate().plusNanos(500_000_000).truncatedTo(ChronoUnit.SECONDS);
        } catch (RuntimeException e) {
            throw new InvalidValueException("날짜를 확인해 주세요.");
        }
    }

    /**
     * 칸의 숫자를 지수 표기 없이 적는다.
     *
     * @param number 숫자
     * @return 글
     */
    static String plain(BigDecimal number) {
        BigDecimal rounded = number.round(PRECISION).stripTrailingZeros();
        return (rounded.scale() < 0 ? rounded.setScale(0) : rounded).toPlainString();
    }

    /**
     * 칸의 글을 객체 요청에 넣을 값으로 바꾼다.
     *
     * @param field 항목
     * @param text  {@link #toText(ClassField, Cell)}의 결과
     * @return 문자열, 예/아니오, 또는 그 목록. 비어 있으면 {@code null}
     */
    Object toValue(ClassField field, String text) {
        if (text.isEmpty()) {
            return null;
        }
        Function<String, Object> convert = item -> toSingleValue(field, item);
        if (!field.multiple()) {
            return convert.apply(text);
        }
        return Arrays.stream(text.split("\n")).map(String::strip).filter(item -> !item.isEmpty()).map(convert)
                .toList();
    }

    private Object toSingleValue(ClassField field, String text) {
        return switch (field.dataType()) {
            case NUMBER -> text.replace(",", "");
            case BOOLEAN -> switch (text) {
                case YES -> true;
                case NO -> false;
                default -> throw new InvalidValueException("'예' 또는 '아니오'로 적어 주세요.");
            };
            case DATETIME -> parseTime(text);
            case CODE, CLASS -> labels.resolve(field, text);
            default -> text;
        };
    }

    private String parseTime(String text) {
        try {
            return LocalDateTime.parse(text, DATE_TIME).atZone(zone).toInstant().toString();
        } catch (DateTimeException e) {
            throw new InvalidValueException("일시를 확인해 주세요. 예: 2027-01-31 09:00:00");
        }
    }
}
