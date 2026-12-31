package io.github.commanea.cmdbserver.object.value;

import io.github.commanea.cmdbserver.schema.ClassField;
import io.github.commanea.cmdbserver.schema.DataType;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

/** 서식 있는 텍스트. 허용한 태그만 남긴 HTML과, 검색에 쓸 앞부분의 글자를 함께 저장한다. */
@Component
class RichTextValueType implements ValueType {

    private static final int PLAIN_LENGTH = 1000;
    private static final Safelist ALLOWED = new Safelist()
            .addTags("p", "br", "h1", "h2", "h3", "strong", "em", "u", "s", "code", "pre", "blockquote", "ul", "ol",
                    "li", "hr", "a")
            .addAttributes("a", "href")
            .addProtocols("a", "href", "http", "https", "mailto");
    private static final Document.OutputSettings OUTPUT = new Document.OutputSettings().prettyPrint(false);

    @Override
    public DataType dataType() {
        return DataType.RICH_TEXT;
    }

    @Override
    public ValueColumn column() {
        return ValueColumn.LONG;
    }

    @Override
    public StoredValue read(JsonNode node, ClassField field, ValueContext context) {
        String html = JsonText.require(node);
        JsonText.check(html, field.maxLength());
        String clean = Jsoup.clean(html, "", ALLOWED, OUTPUT);
        JsonText.check(clean, field.maxLength());
        String plain = Jsoup.parseBodyFragment(clean).text().strip();
        if (plain.isEmpty()) {
            throw new InvalidValueException("내용을 입력해 주세요.");
        }
        return StoredValue.ofRichText(clean, head(plain));
    }

    @Override
    public Object write(ValueRow row) {
        return row.longValue();
    }

    @Override
    public Object operand(String text) {
        return text;
    }

    /** 이모지처럼 두 글자로 저장되는 문자가 반으로 잘리지 않게 한다. */
    private static String head(String text) {
        if (text.length() <= PLAIN_LENGTH) {
            return text;
        }
        return text.substring(0, Character.isHighSurrogate(text.charAt(PLAIN_LENGTH - 1))
                ? PLAIN_LENGTH - 1 : PLAIN_LENGTH);
    }
}
