package io.github.commanea.girorelayagent.sender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.commanea.girorelayagent.relay.RelayException;
import io.github.commanea.girorelayagent.relay.RelayException.Reason;
import io.github.commanea.girorelayagent.relay.RelayFile;
import io.github.commanea.girorelayagent.relay.RelayMessage;
import io.github.commanea.girorelayagent.relay.RelayResult;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 실제 HTTP 서버를 외부 시스템으로 세워 송신 형식과 실패 구분을 확인한다.
 */
class HttpRelaySenderTests {

    private static final Charset EUC_KR = Charset.forName("EUC-KR");

    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final CountDownLatch testFinished = new CountDownLatch(1);
    private HttpServer server;
    private volatile String receivedBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.setExecutor(executor);
        server.start();
    }

    @AfterEach
    void stopServer() {
        testFinished.countDown();
        server.stop(0);
        executor.shutdownNow();
    }

    /** 데이터와 한글 이름의 파일을 multipart로 보내고 응답을 돌려준다. */
    @Test
    void sendsMultipart() {
        respondWith(200, "접수");

        RelayResult result = sender().send(message());

        assertThat(result).isEqualTo(new RelayResult(RelayResult.Status.DELIVERED, "접수"));
        assertThat(receivedBody)
                .contains("name=\"data\"", "application/json", "{\"requestId\":\"R-1\",\"payload\":{\"amount\":1000}}")
                .contains("name=\"files\"; filename=\"고지서.pdf\"", "application/pdf", "파일 내용");
    }

    /** 2xx가 아닌 응답은 거절과 결과를 모르는 것으로 나눈다. */
    @ParameterizedTest
    @CsvSource({"302, REJECTED", "400, REJECTED", "408, RESULT_UNKNOWN", "500, RESULT_UNKNOWN", "504, RESULT_UNKNOWN"})
    void classifiesErrorResponse(int status, Reason reason) {
        respondWith(status, "");

        assertFailure(reason);
    }

    /** 문자 집합을 알려 주지 않는 응답은 설정한 문자 집합으로 읽는다. */
    @Test
    void decodesResponseWithConfiguredCharset() {
        respondWith(200, "text/xml", "접수".getBytes(EUC_KR));

        assertThat(sender().send(message()).externalResponse()).isEqualTo("접수");
    }

    /** http나 https 주소가 아니면 설정을 읽을 때 실패한다. */
    @ParameterizedTest
    @ValueSource(strings = {"relay.example.com/x", "ftp://relay.example.com", "http:/x"})
    void rejectsInvalidUrl(String url) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new HttpRelayProperties(URI.create(url), StandardCharsets.UTF_8));
    }

    /** 자료를 받은 뒤 응답이 없으면 결과를 모르는 것으로 본다. */
    @Test
    void treatsReadTimeoutAsUnknown() {
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            try {
                testFinished.await();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });

        assertFailure(Reason.RESULT_UNKNOWN);
    }

    /** 서버가 꺼져 있으면 전달되지 않은 것으로 본다. */
    @Test
    void treatsRefusedConnectionAsNotConnected() {
        server.stop(0);

        assertFailure(Reason.NOT_CONNECTED);
    }

    private void assertFailure(Reason reason) {
        assertThatExceptionOfType(RelayException.class)
                .isThrownBy(() -> sender().send(message()))
                .satisfies(e -> assertThat(e.getReason()).isEqualTo(reason));
    }

    private void respondWith(int status, String body) {
        respondWith(status, "text/plain;charset=UTF-8", body.getBytes(StandardCharsets.UTF_8));
    }

    private void respondWith(int status, String contentType, byte[] bytes) {
        server.createContext("/", exchange -> {
            receivedBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
    }

    private HttpRelaySender sender() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newHttpClient());
        factory.setReadTimeout(Duration.ofSeconds(1));
        URI url = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
        return new HttpRelaySender(RestClient.builder().requestFactory(factory).build(), new HttpRelayProperties(url, EUC_KR));
    }

    private static RelayMessage message() {
        return new RelayMessage("R-1", Map.of("amount", 1000), List.of(new RelayFile("고지서.pdf",
                MediaType.APPLICATION_PDF, new ByteArrayResource("파일 내용".getBytes(StandardCharsets.UTF_8)))));
    }
}
