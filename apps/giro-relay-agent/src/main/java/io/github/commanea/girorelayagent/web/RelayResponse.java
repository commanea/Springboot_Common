package io.github.commanea.girorelayagent.web;

import io.github.commanea.girorelayagent.relay.RelayResult;

/**
 * 중계 결과 응답.
 *
 * @param requestId        클라이언트가 붙인 요청 번호
 * @param status           처리 상태
 * @param externalResponse 외부 시스템의 응답 본문. 없으면 {@code null}
 */
public record RelayResponse(String requestId, RelayResult.Status status, String externalResponse) {
}
