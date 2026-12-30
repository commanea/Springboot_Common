package io.github.commanea.girorelayagent.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.github.commanea.girorelayagent.relay.RelayResult;
import io.github.commanea.girorelayagent.relay.RelaySender;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 요청을 추적할 수 있는 로그가 남고, 업무 데이터는 남지 않는지 확인한다.
 *
 * <p>화면 출력은 운영체제의 인코딩에 따라 한글이 깨지므로 로그 이벤트를 직접 모아 검사한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RequestLoggingTests {

    private static final String URL = "/api/v1/relays";

    private final Logger rootLogger = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RelaySender sender;

    /** 모든 로그를 모으기 시작한다. */
    @BeforeEach
    void collectLogs() {
        logs.start();
        rootLogger.addAppender(logs);
    }

    /** 다른 테스트에 영향을 주지 않게 모으기를 끝낸다. */
    @AfterEach
    void stopCollectingLogs() {
        rootLogger.detachAppender(logs);
    }

    /** 한 요청의 로그는 모두 같은 추적 번호를 가지며, 데이터와 파일 이름은 남지 않는다. */
    @Test
    void logsAcceptedRequestWithoutBusinessData() throws Exception {
        given(sender.send(any())).willReturn(new RelayResult(RelayResult.Status.DELIVERED, "비밀응답"));

        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-1\",\"payload\":{\"payer\":\"홍길동\"}}"))
                        .file(new MockMultipartFile("files", "고지서.pdf", "application/pdf", new byte[] {1})))
                .andExpect(status().isOk());

        List<String> traceIds = logs.list.stream()
                .map(event -> event.getMDCPropertyMap().get("traceId"))
                .toList();
        assertThat(traceIds).hasSize(3).doesNotContainNull();
        assertThat(traceIds.stream().distinct()).hasSize(1);
        assertThat(messages()).contains("requestId=R-1", "status=200")
                .doesNotContain("홍길동", "고지서.pdf", "비밀응답");
    }

    /** 잘못된 데이터로 거부하면 항목 이름을 남기고 값은 남기지 않는다. */
    @Test
    void logsInvalidFieldsWithoutValues() throws Exception {
        mvc.perform(multipart(URL).file(data("{\"requestId\":\"홍길동\",\"payload\":{}}")))
                .andExpect(status().isBadRequest());

        assertThat(messages()).contains("요청 거부", "requestId", "status=400").doesNotContain("홍길동");
    }

    /** 허용하지 않은 웹페이지의 요청처럼 컨트롤러에 닿기 전에 거부된 요청도 남는다. */
    @Test
    void logsRequestRejectedBeforeController() throws Exception {
        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-2\",\"payload\":{}}"))
                        .header("Origin", "https://example.com"))
                .andExpect(status().isForbidden());

        assertThat(messages()).contains("status=403");
    }

    private String messages() {
        return logs.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining("\n"));
    }

    private static MockMultipartFile data(String json) {
        return new MockMultipartFile("data", null, "application/json", json.getBytes(StandardCharsets.UTF_8));
    }
}
