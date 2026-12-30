package io.github.commanea.girorelayagent.sender;

import io.github.commanea.girorelayagent.relay.RelayException;
import io.github.commanea.girorelayagent.relay.RelayException.Reason;
import io.github.commanea.girorelayagent.relay.RelayFile;
import io.github.commanea.girorelayagent.relay.RelayMessage;
import io.github.commanea.girorelayagent.relay.RelayResult;
import io.github.commanea.girorelayagent.relay.RelaySender;
import java.net.ConnectException;
import java.net.http.HttpConnectTimeoutException;
import java.nio.charset.Charset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import javax.net.ssl.SSLHandshakeException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * 자료를 {@code multipart/form-data}로 만들어 HTTP POST로 보낸다.
 *
 * <p>데이터는 JSON인 {@code data} 파트에, 파일은 {@code files} 파트에 담는다.
 */
class HttpRelaySender implements RelaySender {

    private static final Logger log = LoggerFactory.getLogger(HttpRelaySender.class);

    private final RestClient restClient;
    private final HttpRelayProperties properties;

    /**
     * 보낼 곳을 정해 송신기를 만든다.
     *
     * @param restClient HTTP 클라이언트
     * @param properties HTTP 송신 설정
     */
    HttpRelaySender(RestClient restClient, HttpRelayProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
        log.info("HTTP 송신으로 동작합니다. 받은 자료를 외부 시스템으로 보냅니다.");
    }

    /**
     * {@inheritDoc}
     *
     * <p>2xx 응답만 정상으로 본다. 5xx와 408은 중간 장비의 시간 초과처럼 외부 시스템이 이미 처리한 뒤일 수 있으므로
     * 거절이 아니라 결과를 모르는 것으로 본다.
     */
    @Override
    public RelayResult send(RelayMessage message) {
        try {
            ResponseEntity<byte[]> response = restClient.post()
                    .uri(properties.url())
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(toParts(message))
                    .retrieve()
                    .onStatus(status -> !status.is2xxSuccessful(), (request, reply) -> {
                        throw errorResponse(reply.getStatusCode());
                    })
                    .toEntity(byte[].class);
            log.info("외부 시스템 응답: requestId={}, HTTP {}",
                    message.requestId(), response.getStatusCode().value());
            return new RelayResult(RelayResult.Status.DELIVERED, decode(response));
        } catch (RestClientException e) {
            if (isConnectFailure(e)) {
                throw new RelayException(Reason.NOT_CONNECTED, "외부 시스템에 연결하지 못했습니다.", e);
            }
            throw new RelayException(Reason.RESULT_UNKNOWN,
                    "외부 시스템의 처리 결과를 확인하지 못했습니다. 이미 처리되었을 수 있습니다.", e);
        }
    }

    private static RelayException errorResponse(HttpStatusCode status) {
        boolean unknown = status.is5xxServerError() || status.isSameCodeAs(HttpStatus.REQUEST_TIMEOUT);
        return new RelayException(unknown ? Reason.RESULT_UNKNOWN : Reason.REJECTED,
                "외부 시스템이 오류로 응답했습니다. (HTTP " + status.value() + ")", null);
    }

    private String decode(ResponseEntity<byte[]> response) {
        byte[] body = response.getBody();
        if (body == null) {
            return null;
        }
        Charset charset = Optional.ofNullable(response.getHeaders().getContentType())
                .map(MediaType::getCharset)
                .orElse(properties.responseCharset());
        return new String(body, charset);
    }

    private static MultiValueMap<String, Object> toParts(RelayMessage message) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("requestId", message.requestId());
        data.put("payload", message.payload());

        HttpHeaders dataHeaders = new HttpHeaders();
        dataHeaders.setContentType(MediaType.APPLICATION_JSON);

        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("data", new HttpEntity<>(data, dataHeaders));
        message.files().forEach(file -> parts.add("files", toPart(file)));
        return parts;
    }

    private static HttpEntity<Resource> toPart(RelayFile file) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(file.contentType());
        headers.setContentDisposition(ContentDisposition.formData()
                .name("files")
                .filename(file.filename())
                .build());
        return new HttpEntity<>(file.content(), headers);
    }

    private static boolean isConnectFailure(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConnectException || cause instanceof HttpConnectTimeoutException
                    || cause instanceof SSLHandshakeException) {
                return true;
            }
        }
        return false;
    }
}
