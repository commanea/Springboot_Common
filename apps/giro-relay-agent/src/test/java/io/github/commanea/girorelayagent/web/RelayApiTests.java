package io.github.commanea.girorelayagent.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.commanea.girorelayagent.relay.RelayException;
import io.github.commanea.girorelayagent.relay.RelayMessage;
import io.github.commanea.girorelayagent.relay.RelayResult;
import io.github.commanea.girorelayagent.relay.RelaySender;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 수신 API의 요청 해석과 응답 형식을 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RelayApiTests {

    private static final String URL = "/api/v1/relays";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RelaySender sender;

    /** 데이터와 여러 파일이 값의 손실 없이 송신부에 전달된다. */
    @Test
    void relaysDataAndFiles() throws Exception {
        given(sender.send(any())).willReturn(new RelayResult(RelayResult.Status.DELIVERED, "OK"));

        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-1\",\"payload\":{\"amount\":12345678901234567.10,\"memo\":null}}"))
                        .file(file("C:\\giro\\고지서.pdf", "pdf"))
                        .file(file("b.txt", "text")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestId").value("R-1"))
                .andExpect(jsonPath("$.status").value("DELIVERED"))
                .andExpect(jsonPath("$.externalResponse").value("OK"));

        ArgumentCaptor<RelayMessage> captor = ArgumentCaptor.forClass(RelayMessage.class);
        then(sender).should().send(captor.capture());
        RelayMessage message = captor.getValue();
        assertThat(message.payload())
                .containsEntry("amount", new BigDecimal("12345678901234567.10"))
                .containsEntry("memo", null);
        assertThat(message.files()).extracting("filename").containsExactly("고지서.pdf", "b.txt");
    }

    /** 파일 없이 데이터만 보낼 수 있다. */
    @Test
    void acceptsRequestWithoutFiles() throws Exception {
        given(sender.send(any())).willReturn(new RelayResult(RelayResult.Status.SIMULATED, null));

        mvc.perform(multipart(URL).file(data("{\"requestId\":\"R-2\",\"payload\":{}}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SIMULATED"));
    }

    /** 잘못된 항목을 알려 주고 외부로 보내지 않는다. */
    @Test
    void rejectsInvalidData() throws Exception {
        mvc.perform(multipart(URL).file(data("{\"requestId\":\"줄\\n바꿈\"}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.invalidFields.length()").value(2));

        then(sender).shouldHaveNoInteractions();
    }

    /** 빈 파일은 외부로 보내지 않는다. */
    @Test
    void rejectsEmptyFile() throws Exception {
        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-3\",\"payload\":{}}"))
                        .file(file("empty.pdf", "")))
                .andExpect(status().isBadRequest());

        then(sender).shouldHaveNoInteractions();
    }

    /** 처리하지 못하는 파트가 있으면 파일을 빠뜨리고 보내는 대신 거부한다. */
    @Test
    void rejectsPartsThatWouldBeDropped() throws Exception {
        MockMultipartFile data = data("{\"requestId\":\"R-6\",\"payload\":{}}");

        mvc.perform(multipart(URL).file(data).file(new MockMultipartFile("file", "a.txt", null, new byte[] {1})))
                .andExpect(status().isBadRequest());
        mvc.perform(multipart(URL).file(data).param("files", "이름 없는 파일"))
                .andExpect(status().isBadRequest());

        then(sender).shouldHaveNoInteractions();
    }

    /** 와일드카드 파일 형식은 보낼 수 없으므로 일반 형식으로 바꾼다. */
    @Test
    void replacesWildcardContentType() throws Exception {
        given(sender.send(any())).willReturn(new RelayResult(RelayResult.Status.SIMULATED, null));

        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-7\",\"payload\":{}}"))
                        .file(new MockMultipartFile("files", "a.png", "image/*", new byte[] {1})))
                .andExpect(status().isOk());

        ArgumentCaptor<RelayMessage> captor = ArgumentCaptor.forClass(RelayMessage.class);
        then(sender).should().send(captor.capture());
        assertThat(captor.getValue().files().get(0).contentType()).isEqualTo(MediaType.APPLICATION_OCTET_STREAM);
    }

    /** 허용하지 않은 호스트 이름으로 온 요청은 거부한다. */
    @Test
    void rejectsUnknownHost() throws Exception {
        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-8\",\"payload\":{}}"))
                        .with(request -> {
                            request.setServerName("example.com");
                            return request;
                        }))
                .andExpect(status().isForbidden());

        then(sender).shouldHaveNoInteractions();
    }

    /** 다른 사이트의 웹페이지가 보낸 요청은 거부한다. */
    @Test
    void rejectsCrossOriginRequest() throws Exception {
        mvc.perform(multipart(URL)
                        .file(data("{\"requestId\":\"R-4\",\"payload\":{}}"))
                        .header("Origin", "https://example.com"))
                .andExpect(status().isForbidden());

        then(sender).shouldHaveNoInteractions();
    }

    /** 송신 실패 이유에 따라 상태 코드가 달라진다. */
    @ParameterizedTest
    @CsvSource({"NOT_CONNECTED, 502", "REJECTED, 502", "RESULT_UNKNOWN, 504"})
    void reportsRelayFailure(RelayException.Reason reason, int expectedStatus) throws Exception {
        given(sender.send(any())).willThrow(new RelayException(reason, "실패", null));

        mvc.perform(multipart(URL).file(data("{\"requestId\":\"R-5\",\"payload\":{}}")))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.reason").value(reason.name()));
    }

    private static MockMultipartFile data(String json) {
        return new MockMultipartFile("data", null, "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    private static MockMultipartFile file(String name, String content) {
        return new MockMultipartFile("files", name, "application/pdf", content.getBytes(StandardCharsets.UTF_8));
    }
}
