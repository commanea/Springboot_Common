package io.github.commanea.girorelayagent.relay;

import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;

/**
 * 자료와 함께 보낼 파일.
 *
 * @param filename    경로를 뺀 파일 이름
 * @param contentType 파일 형식
 * @param content     파일 내용. 요청을 처리하는 동안에만 읽을 수 있다
 */
public record RelayFile(String filename, MediaType contentType, Resource content) {
}
