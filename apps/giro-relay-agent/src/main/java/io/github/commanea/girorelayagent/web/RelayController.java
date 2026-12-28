package io.github.commanea.girorelayagent.web;

import io.github.commanea.girorelayagent.relay.RelayMessage;
import io.github.commanea.girorelayagent.relay.RelayResult;
import io.github.commanea.girorelayagent.relay.RelayService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartHttpServletRequest;

/**
 * 윈도우 클라이언트에서 데이터와 파일을 받는 API.
 */
@RestController
@RequestMapping("/api/v1/relays")
class RelayController {

    private final RelayService relayService;
    private final RelayFileExtractor fileExtractor;

    /**
     * 필요한 객체를 받아 컨트롤러를 만든다.
     *
     * @param relayService  중계 서비스
     * @param fileExtractor 파일을 꺼내는 객체
     */
    RelayController(RelayService relayService, RelayFileExtractor fileExtractor) {
        this.relayService = relayService;
        this.fileExtractor = fileExtractor;
    }

    /**
     * 데이터와 파일을 받아 외부 시스템으로 보내고, 응답을 받을 때까지 기다린다.
     *
     * @param data    JSON 형식의 {@code data} 파트
     * @param request {@code files} 파트를 꺼낼 요청. 파일은 여러 개를 보내거나 뺄 수 있다
     * @return 중계 결과
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    RelayResponse relay(@Valid @RequestPart("data") RelayRequest data, MultipartHttpServletRequest request) {
        RelayResult result = relayService.relay(
                new RelayMessage(data.requestId(), data.payload(), fileExtractor.extract(request)));
        return new RelayResponse(data.requestId(), result.status(), result.externalResponse());
    }
}
