package io.github.commanea.girorelayagent.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.commanea.girorelayagent.relay.RelayResult;
import io.github.commanea.girorelayagent.relay.RelaySender;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 요청을 추적할 수 있는 로그가 남고, 업무 데이터는 남지 않는지 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class RequestLoggingTests {

    private static final String URL = "/api/v1/relays";
    private static final Pattern TRACE_ID = Pattern.compile("\\[([0-9a-f]{8})] .*(?:중계 시작|중계 완료|요청 처리)");

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RelaySender sender;

    /** 한 요청의 로그는 모두 같은 추적 번호를 가지며, 데이터와 파일 이름은 남지 않는다. */
    @Test
    void logsAcceptedRequestWithoutBusinessData(CapturedOutput output) throws Exception {
        given(sender.send(any())).willReturn(new RelayResult(RelayResult.Status.DELIVERED, "비밀응답"));

        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-1\",\"payload\":{\"payer\":\"홍길동\"}}"))
                        .file(new MockMultipartFile("files", "고지서.pdf", "application/pdf", new byte[] {1})))
                .andExpect(status().isOk());

        List<String> traceIds = TRACE_ID.matcher(output).results().map(MatchResult::group)
                .map(line -> line.substring(1, 9)).toList();
        assertThat(traceIds).hasSize(3);
        assertThat(traceIds.stream().distinct()).hasSize(1);
        assertThat(output).contains("requestId=R-1", "status=200")
                .doesNotContain("홍길동", "고지서.pdf", "비밀응답");
    }

    /** 잘못된 데이터로 거부하면 항목 이름을 남기고 값은 남기지 않는다. */
    @Test
    void logsInvalidFieldsWithoutValues(CapturedOutput output) throws Exception {
        mvc.perform(multipart(URL).file(data("{\"requestId\":\"홍길동\",\"payload\":{}}")))
                .andExpect(status().isBadRequest());

        assertThat(output).contains("요청 거부", "requestId", "status=400").doesNotContain("홍길동");
    }

    /** 허용하지 않은 웹페이지의 요청처럼 컨트롤러에 닿기 전에 거부된 요청도 남는다. */
    @Test
    void logsRequestRejectedBeforeController(CapturedOutput output) throws Exception {
        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-2\",\"payload\":{}}"))
                        .header("Origin", "https://example.com"))
                .andExpect(status().isForbidden());

        assertThat(output).contains("status=403");
    }

    private static MockMultipartFile data(String json) {
        return new MockMultipartFile("data", null, "application/json", json.getBytes(StandardCharsets.UTF_8));
    }
}
