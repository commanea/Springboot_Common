import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 실행 중인 서버에 부하를 주고 응답 시간을 잰다. JDK만 있으면 실행된다.
 *
 * <p>클래스 {@code LoadTest}와 객체를 만들므로 시험용 DB로 띄운 서버에만 쓴다.
 *
 * <pre>{@code
 * CMDB_LOAD_PASSWORD='관리자 비밀번호' java scripts/LoadTest.java
 * }</pre>
 */
public final class LoadTest {

    private static final String URL = setting("CMDB_LOAD_URL", "http://localhost:8090") + "/api/v1";
    private static final String LOGIN_ID = setting("CMDB_LOAD_LOGIN", "admin");
    private static final int OBJECTS = Integer.parseInt(setting("CMDB_LOAD_OBJECTS", "100000"));
    private static final int USERS = Integer.parseInt(setting("CMDB_LOAD_USERS", "50"));
    private static final int SECONDS = Integer.parseInt(setting("CMDB_LOAD_SECONDS", "60"));
    private static final int SEED_THREADS = 16;
    private static final Duration TOKEN_AGE = Duration.ofMinutes(10);

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final Map<String, ConcurrentLinkedQueue<Long>> times = new TreeMap<>();
    private final AtomicInteger errors = new AtomicInteger();
    private final AtomicReference<String> token = new AtomicReference<>();
    private volatile long loggedInAt;

    private LoadTest() {
        for (String name : List.of("1 목록", "2 이름 검색", "3 숫자 조건", "4 상세", "5 수정")) {
            times.put(name, new ConcurrentLinkedQueue<>());
        }
    }

    /**
     * 데이터를 채운 뒤 부하를 주고 결과를 출력한다.
     *
     * @param args 쓰지 않는다. 설정은 환경 변수로 한다
     * @throws Exception 서버에 연결하지 못한 경우
     */
    public static void main(String[] args) throws Exception {
        new LoadTest().run();
    }

    private void run() throws Exception {
        login();
        createClass();
        seed();
        System.out.printf("동시 사용자 %d명, %d초%n", USERS, SECONDS);
        String[] ids = sampleIds();
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(SECONDS);
        ExecutorService users = Executors.newFixedThreadPool(USERS);
        for (int i = 0; i < USERS; i++) {
            users.submit(() -> {
                while (System.nanoTime() < end) {
                    act(ids);
                }
            });
        }
        users.shutdown();
        users.awaitTermination(SECONDS + 60L, TimeUnit.SECONDS);
        report();
    }

    private void act(String[] ids) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        String list = "/classes/LoadTest/objects?size=20&";
        int dice = random.nextInt(100);
        if (dice < 40) {
            measure("1 목록", "GET", list + "page=" + random.nextInt(10), null);
        } else if (dice < 60) {
            measure("2 이름 검색", "GET", list + "keyword=" + encode("부하 " + random.nextInt(1000)), null);
        } else if (dice < 70) {
            measure("3 숫자 조건", "GET", list + "filter=" + encode("amount:gte:" + (900 + random.nextInt(100))), null);
        } else {
            String path = "/objects/" + ids[random.nextInt(ids.length)];
            String body = measure("4 상세", "GET", path, null);
            Matcher version = Pattern.compile("\"version\":(\\d+)").matcher(body == null ? "" : body);
            if (dice >= 90 && version.find()) {
                measure("5 수정", "PUT", path, "{\"version\":" + version.group(1) + ",\"values\":{\"amount\":"
                        + random.nextInt(1000) + "}}");
            }
        }
    }

    private String measure(String name, String method, String path, String body) {
        long start = System.nanoTime();
        try {
            HttpResponse<String> response = call(method, path, body);
            times.get(name).add(System.nanoTime() - start);
            // 두 사용자가 같은 객체를 고치면 409가 정상이다.
            if (response.statusCode() >= 400 && response.statusCode() != 409) {
                errors.incrementAndGet();
                return null;
            }
            return response.body();
        } catch (Exception e) {
            errors.incrementAndGet();
            return null;
        }
    }

    private void report() {
        System.out.printf("%-12s %8s %8s %8s %8s %8s%n", "요청", "횟수", "초당", "중간", "95%", "99%");
        int total = 0;
        for (Map.Entry<String, ConcurrentLinkedQueue<Long>> entry : times.entrySet()) {
            long[] sorted = entry.getValue().stream().mapToLong(Long::longValue).sorted().toArray();
            total += sorted.length;
            System.out.printf("%-12s %8d %8.1f %6dms %6dms %6dms%n", entry.getKey(), sorted.length,
                    (double) sorted.length / SECONDS, percentile(sorted, 50), percentile(sorted, 95),
                    percentile(sorted, 99));
        }
        System.out.printf("모두 %d건, 초당 %.1f건, 실패 %d건%n", total, (double) total / SECONDS, errors.get());
    }

    private static long percentile(long[] sorted, int percent) {
        return sorted.length == 0 ? 0
                : TimeUnit.NANOSECONDS.toMillis(sorted[Math.min(sorted.length - 1, sorted.length * percent / 100)]);
    }

    private synchronized void login() throws Exception {
        if (System.nanoTime() - loggedInAt < TOKEN_AGE.toNanos() && token.get() != null) {
            return;
        }
        String password = setting("CMDB_LOAD_PASSWORD", "");
        HttpRequest request = HttpRequest.newBuilder(URI.create(URL + "/auth/login"))
                .header("Content-Type", "application/json")
                .POST(BodyPublishers.ofString("{\"loginId\":\"" + LOGIN_ID + "\",\"password\":\"" + password + "\"}"))
                .build();
        HttpResponse<String> response = client.send(request, BodyHandlers.ofString());
        Matcher matcher = Pattern.compile("\"accessToken\":\"([^\"]+)\"").matcher(response.body());
        if (!matcher.find()) {
            throw new IllegalStateException("로그인하지 못했습니다: " + response.statusCode());
        }
        token.set(matcher.group(1));
        loggedInAt = System.nanoTime();
    }

    private HttpResponse<String> call(String method, String path, String body) throws Exception {
        if (System.nanoTime() - loggedInAt > TOKEN_AGE.toNanos()) {
            login();
        }
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(URL + path)).timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + token.get()).header("Content-Type", "application/json");
        request.method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
        return client.send(request.build(), BodyHandlers.ofString());
    }

    private void createClass() throws Exception {
        if (call("GET", "/classes/LoadTest", null).statusCode() == 200) {
            return;
        }
        String fields = field("name", "이름", "text", true) + "," + field("amount", "수량", "number", false);
        HttpResponse<String> response = call("POST", "/classes", "{\"code\":\"LoadTest\",\"name\":\"부하 시험\","
                + "\"abstractClass\":false,\"sortOrder\":999,\"version\":0,\"fields\":[" + fields + "]}");
        if (response.statusCode() != 201) {
            throw new IllegalStateException("개체유형을 만들지 못했습니다: " + response.body());
        }
    }

    private String field(String code, String name, String attribute, boolean title) throws Exception {
        String attributes = call("GET", "/attributes?size=100&keyword=" + attribute, null).body();
        Matcher id = Pattern.compile("\"id\":\"([^\"]+)\",\"code\":\"" + attribute + "\"").matcher(attributes);
        if (!id.find()) {
            throw new IllegalStateException("속성이 없습니다: " + attribute);
        }
        return "{\"code\":\"" + code + "\",\"name\":\"" + name + "\",\"attributeId\":\"" + id.group(1)
                + "\",\"title\":" + title + ",\"required\":" + title + ",\"searchable\":" + title
                + ",\"unique\":false,\"multiple\":false,\"listed\":true}";
    }

    private void seed() throws Exception {
        Matcher total = Pattern.compile("\"total\":(\\d+)")
                .matcher(call("GET", "/classes/LoadTest/objects?size=1", null).body());
        int missing = OBJECTS - (total.find() ? Integer.parseInt(total.group(1)) : 0);
        if (missing <= 0) {
            return;
        }
        long start = System.nanoTime();
        AtomicInteger next = new AtomicInteger();
        ExecutorService threads = Executors.newFixedThreadPool(SEED_THREADS);
        for (int i = 0; i < SEED_THREADS; i++) {
            threads.submit(() -> {
                for (int n = next.getAndIncrement(); n < missing; n = next.getAndIncrement()) {
                    String body = "{\"values\":{\"name\":\"부하 " + n + "\",\"amount\":" + n % 1000 + "}}";
                    if (call("POST", "/classes/LoadTest/objects", body).statusCode() != 201) {
                        errors.incrementAndGet();
                    }
                }
                return null;
            });
        }
        threads.shutdown();
        threads.awaitTermination(1, TimeUnit.HOURS);
        double seconds = (System.nanoTime() - start) / 1e9;
        System.out.printf("객체 %d건을 %.0f초에 등록했습니다. 초당 %.0f건%n", missing, seconds, missing / seconds);
    }

    private String[] sampleIds() throws Exception {
        String body = call("GET", "/classes/LoadTest/objects?size=100&page=" + 5, null).body();
        String[] ids = Pattern.compile("\\{\"id\":\"([^\"]+)\"").matcher(body).results().map(match -> match.group(1))
                .toArray(String[]::new);
        if (ids.length == 0) {
            throw new IllegalStateException("객체가 없습니다: " + Arrays.toString(ids));
        }
        return ids;
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    private static String setting(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
