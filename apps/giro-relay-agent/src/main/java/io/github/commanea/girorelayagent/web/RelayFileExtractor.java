package io.github.commanea.girorelayagent.web;

import io.github.commanea.girorelayagent.relay.RelayFile;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

/**
 * 멀티파트 요청에서 중계할 파일을 꺼낸다.
 *
 * <p>파일이 빠진 채로 전송되는 일이 없도록, 처리하지 못하는 파트가 있으면 요청 전체를 거부한다.
 */
@Component
class RelayFileExtractor {

    private static final String DATA_PART = "data";
    private static final String FILES_PART = "files";

    /**
     * {@code files} 파트의 파일을 모두 꺼낸다.
     *
     * @param request 멀티파트 요청
     * @return 중계할 파일. 없으면 빈 목록
     * @throws ResponseStatusException 모르는 파트가 있거나, 파일에 이름이나 내용이 없는 경우
     */
    List<RelayFile> extract(MultipartHttpServletRequest request) {
        rejectUnknownParts(request);
        return request.getFiles(FILES_PART).stream().map(RelayFileExtractor::toRelayFile).toList();
    }

    private static void rejectUnknownParts(MultipartHttpServletRequest request) {
        // 파일 이름이 없는 파트는 파일이 아니라 파라미터로 들어온다.
        if (request.getParameterMap().containsKey(FILES_PART)) {
            throw badRequest("files 파트에 파일 이름이 없습니다.");
        }
        Set<String> names = new HashSet<>(request.getMultiFileMap().keySet());
        names.addAll(request.getParameterMap().keySet());
        names.removeAll(Set.of(DATA_PART, FILES_PART));
        if (!names.isEmpty()) {
            throw badRequest("data와 files가 아닌 항목이 있습니다.");
        }
    }

    private static RelayFile toRelayFile(MultipartFile file) {
        String filename = cleanFilename(file.getOriginalFilename());
        if (!StringUtils.hasText(filename) || file.isEmpty()) {
            throw badRequest("이름이 없거나 비어 있는 파일이 있습니다.");
        }
        return new RelayFile(filename, parseContentType(file.getContentType()), file.getResource());
    }

    /**
     * 클라이언트 PC의 폴더 경로와 제어 문자를 뺀다.
     */
    private static String cleanFilename(String original) {
        if (original == null) {
            return "";
        }
        String name = original.substring(Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\')) + 1);
        return name.replaceAll("\\p{Cntrl}", "");
    }

    private static MediaType parseContentType(String contentType) {
        if (!StringUtils.hasText(contentType)) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        try {
            MediaType mediaType = MediaType.parseMediaType(contentType);
            return mediaType.isConcrete() ? mediaType : MediaType.APPLICATION_OCTET_STREAM;
        } catch (InvalidMediaTypeException e) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }
}
