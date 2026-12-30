package io.github.commanea.cmdbserver;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.dhatim.fastexcel.Workbook;
import org.dhatim.fastexcel.Worksheet;
import org.dhatim.fastexcel.reader.Cell;
import org.dhatim.fastexcel.reader.CellType;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;

/** 엑셀 내보내기와 가져오기의 테스트. */
class ExcelApiTests extends ApiTestSupport {

    private static final String SEOUL = "zone=Asia/Seoul";

    private String admin;
    private String target;
    private String className;

    @BeforeEach
    void setUp() {
        admin = adminToken();
        target = createClass(admin, null, titleField(admin),
                field("no", attributeId(admin, "text"), "unique", "searchable"));
        String reference = createAttribute(admin, "CLASS", Map.of("refClassCode", target));
        className = createClass(admin, null, titleField(admin),
                field("amount", attributeId(admin, "number"), "listed"),
                field("day", attributeId(admin, "date")), field("at", attributeId(admin, "dateTime")),
                field("used", attributeId(admin, "yesNo")), field("tags", attributeId(admin, "text"), "multiple"),
                field("ref", reference), field("key", attributeId(admin, "text"), "unique"));
    }

    private byte[] export(String token, String query) throws Exception {
        MockHttpServletResponse response = exportResponse(token, query);
        assertThat(response.getStatus()).isEqualTo(200);
        return response.getContentAsByteArray();
    }

    private MockHttpServletResponse exportResponse(String token, String query) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders
                .get(java.net.URI.create("/api/v1/classes/" + className + "/excel?" + query))
                .header("Authorization", "Bearer " + token)).andReturn().getResponse();
    }

    private Response load(String token, byte[] content, String query) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "a.xlsx", "application/octet-stream", content);
        return toResponse(mockMvc.perform(MockMvcRequestBuilders
                .multipart(java.net.URI.create("/api/v1/classes/" + className + "/excel?" + query)).file(file)
                .header("Authorization", "Bearer " + token)).andReturn().getResponse());
    }

    private static List<List<Object>> read(byte[] content) throws Exception {
        try (ReadableWorkbook workbook = new ReadableWorkbook(new ByteArrayInputStream(content))) {
            List<List<Object>> rows = new ArrayList<>();
            workbook.getFirstSheet().read().forEach(row -> {
                List<Object> values = new ArrayList<>();
                for (Cell cell : row) {
                    values.add(cell == null || cell.getType() == CellType.EMPTY ? null
                            : cell.getType() == CellType.NUMBER ? cell.asNumber() : cell.asString());
                }
                rows.add(values);
            });
            return rows;
        }
    }

    private static byte[] sheet(List<List<Object>> rows) throws Exception {
        return sheet(sheet -> {
            for (int row = 0; row < rows.size(); row++) {
                for (int column = 0; column < rows.get(row).size(); column++) {
                    Object value = rows.get(row).get(column);
                    if (value instanceof Number number) {
                        sheet.value(row, column, number);
                    } else if (value instanceof LocalDateTime time) {
                        sheet.value(row, column, time);
                    } else if (value instanceof Boolean bool) {
                        sheet.value(row, column, bool);
                    } else if (value != null) {
                        sheet.value(row, column, (String) value);
                    }
                }
            }
        });
    }

    private static byte[] sheet(Consumer<Worksheet> writer) throws Exception {
        ByteArrayOutputStream content = new ByteArrayOutputStream();
        try (Workbook workbook = new Workbook(content, "test", "1.0")) {
            writer.accept(workbook.newWorksheet("Sheet1"));
        }
        return content.toByteArray();
    }

    private JsonNode find(String name) {
        return get("/classes/" + className + "/objects?filter=name:eq:" + encode(name), admin).expect(200)
                .get("items");
    }

    private static void assertCounts(JsonNode result, boolean saved, int created, int updated, int unchanged) {
        assertThat(result.get("errors").size()).as("%s", result).isZero();
        assertThat(result.get("saved").booleanValue()).isEqualTo(saved);
        assertThat(result.get("created").intValue()).isEqualTo(created);
        assertThat(result.get("updated").intValue()).isEqualTo(updated);
        assertThat(result.get("unchanged").intValue()).isEqualTo(unchanged);
    }

    private String fullObject(String name) {
        String targetId = id(createObject(admin, target, Map.of("name", "본사", "no", unique("T"))));
        return id(createObject(admin, className, Map.of("name", name, "amount", new BigDecimal("1234567.25"), "day",
                "2026-02-03", "at", "2026-02-03T15:30:15Z", "used", true, "tags", List.of("a", "b"), "ref",
                targetId)));
    }

    @Test
    void exportedFileCanBeLoadedBackWithoutChanges() throws Exception {
        String id = fullObject("=1+1");
        byte[] content = export(admin, SEOUL);
        List<List<Object>> rows = read(content);
        assertThat(rows.get(0)).containsExactly("ID", "버전", "name", "amount", "day", "at", "used", "tags", "ref",
                "key");
        assertThat(rows.get(1).get(0)).isEqualTo(id);
        assertThat(rows.get(1).get(2)).isEqualTo("=1+1");
        assertThat((BigDecimal) rows.get(1).get(3)).isEqualByComparingTo("1234567.25");
        assertThat(rows.get(1).get(6)).isEqualTo("예");
        assertThat(rows.get(1).get(7)).isEqualTo("a\nb");
        assertThat((String) rows.get(1).get(8)).startsWith("본사 [T");
        assertCounts(load(admin, content, SEOUL).expect(200), true, 0, 0, 1);
        assertThat(get("/objects/" + id, admin).expect(200).get("version").intValue()).isZero();
    }

    @Test
    void exportAppliesConditionsAndTemplateHasOnlyHeader() throws Exception {
        createObject(admin, className, Map.of("name", "small", "amount", 1)).expect(201);
        createObject(admin, className, Map.of("name", "big", "amount", 100)).expect(201);
        assertThat(read(export(admin, "filter=amount:gte:50")).stream().skip(1).map(row -> row.get(2)))
                .containsExactly("big");
        assertThat(read(export(admin, "template=true"))).hasSize(1);
        assertThat(exportResponse(admin, "zone=Nowhere/None").getStatus()).isEqualTo(400);
        assertThat(exportResponse(createUser(admin).token(), "").getStatus()).isEqualTo(403);
        assertThat(get("/audit-logs?event=EXPORT", admin).expect(200).get("total").longValue()).isPositive();
    }

    @Test
    void createsAndUpdatesTogether() throws Exception {
        String id = fullObject("old");
        String no = unique("T");
        String other = id(createObject(admin, target, Map.of("name", "지사", "no", no)));
        List<Object> header = List.of("ID", "버전", "name", "amount", "at", "used", "tags", "ref");
        byte[] content = sheet(List.of(header,
                java.util.Arrays.asList(id, 0, "old", null, LocalDateTime.of(2026, 2, 4, 0, 30, 15), false, "a\nb",
                        no),
                java.util.Arrays.asList(null, null, "new", "1,000", "2026-03-01 09:00:00", "예", null, "지사")));

        assertCounts(load(admin, content, "dryRun=true&" + SEOUL).expect(200), false, 1, 1, 0);
        assertThat(find("new").size()).isZero();
        assertCounts(load(admin, content, SEOUL).expect(200), true, 1, 1, 0);

        JsonNode updated = get("/objects/" + id, admin).expect(200).get("values");
        assertThat(updated.get("amount")).isNull();
        assertThat(updated.get("used").booleanValue()).isFalse();
        assertThat(updated.get("at").stringValue()).isEqualTo("2026-02-03T15:30:15Z");
        assertThat(updated.get("day").stringValue()).isEqualTo("2026-02-03");
        assertThat(updated.get("ref").get("id").stringValue()).isEqualTo(other);
        JsonNode created = find("new").get(0).get("values");
        assertThat(created.get("amount").decimalValue()).isEqualByComparingTo("1000");
        assertThat(created.get("at").stringValue()).isEqualTo("2026-03-01T00:00:00Z");
        assertThat(load(admin, content, SEOUL).expect(200).get("errors").size()).isPositive();
    }

    @Test
    void reportsEveryErrorAndSavesNothing() throws Exception {
        createObject(admin, target, Map.of("name", "같은이름")).expect(201);
        createObject(admin, target, Map.of("name", "같은이름")).expect(201);
        String key = unique("K");
        byte[] content = sheet(List.of(List.of("name", "amount", "day", "used", "ref", "key"),
                java.util.Arrays.asList("good", 1, null, null, null, key),
                java.util.Arrays.asList(null, "many", null, null, null, null),
                java.util.Arrays.asList("x", null, null, "maybe", "같은이름", null),
                java.util.Arrays.asList("y", null, "2026-13-01", null, null, null),
                java.util.Arrays.asList("z", null, null, null, "없는대상", key)));
        JsonNode result = load(admin, content, "").expect(200);
        List<String> places = result.get("errors").valueStream()
                .map(error -> error.get("row").intValue() + ":" + error.get("column").stringValue()).toList();
        assertThat(places).contains("3:name", "3:amount", "4:used", "4:ref", "5:day", "6:ref");
        assertThat(result.get("saved").booleanValue()).isFalse();
        assertThat(find("good").size()).isZero();

        byte[] duplicated = sheet(List.of(List.of("name", "key"), List.of("a", key), List.of("b", key)));
        JsonNode error = load(admin, duplicated, "").expect(200).get("errors").get(0);
        assertThat(error.get("row").intValue()).isEqualTo(3);
        assertThat(error.get("column").stringValue()).isEqualTo("key");
    }

    @Test
    void rejectsWrongFiles() throws Exception {
        load(admin, "not excel".getBytes(), "").expect(400);
        load(admin, sheet(List.of(List.of("name"))), "").expect(400);
        load(admin, sheet(List.of(List.of("name", "없는 열"), List.of("a", "b"))), "").expect(400);
        load(admin, sheet(List.of(List.of("name", "name"), List.of("a", "b"))), "").expect(400);
        ByteArrayOutputStream bomb = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bomb)) {
            zip.putNextEntry(new ZipEntry("xl/workbook.xml"));
            byte[] zeros = new byte[1024 * 1024];
            for (int i = 0; i < 101; i++) {
                zip.write(zeros);
            }
        }
        load(admin, bomb.toByteArray(), "").expect(400);
    }

    @Test
    void appliesPermissionsToEachRow() throws Exception {
        TestUser reader = createUser(admin, "class:" + className + " READ");
        byte[] created = sheet(List.of(List.of("name"), List.of("a")));
        assertThat(load(reader.token(), created, "").expect(200).get("errors").size()).isEqualTo(1);
        load(createUser(admin).token(), created, "").expect(403);

        fullObject("secret");
        List<List<Object>> rows = read(export(reader.token(), ""));
        assertThat(rows.get(1).get(8)).isEqualTo("본사");

        String foreign = id(createObject(admin, target, Map.of("name", "other")));
        byte[] wrongClass = sheet(List.of(List.of("ID", "버전", "name"), List.of(foreign, 0, "changed")));
        assertThat(load(admin, wrongClass, "").expect(200).get("errors").size()).isEqualTo(1);
    }

    @Test
    void loadsSubclassesByName() throws Exception {
        String child = createClass(admin, className);
        byte[] content = sheet(List.of(List.of("클래스", "name"), List.of(child, "child"), List.of("없음", "x")));
        assertThat(load(admin, content, "").expect(200).get("errors").get(0).get("column").stringValue())
                .isEqualTo("클래스");
        byte[] good = sheet(List.of(List.of("클래스", "name"), List.of(child, "child")));
        assertCounts(load(admin, good, "").expect(200), true, 1, 0, 0);
        assertThat(find("child").get(0).get("classCode").stringValue()).isEqualTo(child);
        assertThat(read(export(admin, "")).get(0)).startsWith("ID", "버전", "클래스");
    }
}
