package io.github.commanea.cmdbserver.file;

import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/** 파일의 앞부분이 확장자와 맞는지 검사한다. 앞부분이 정해지지 않은 형식은 검사하지 않는다. */
final class FileSignatures {

    /** 검사에 필요한 바이트 수. */
    static final int LENGTH = 16;

    private static final String ZIP = "504b03";
    private static final String OLE = "d0cf11e0a1b11ae1";
    private static final Map<String, List<String>> SIGNATURES = Map.ofEntries(
            Map.entry("pdf", List.of("255044462d")),
            Map.entry("png", List.of("89504e470d0a1a0a")),
            Map.entry("jpg", List.of("ffd8ff")),
            Map.entry("jpeg", List.of("ffd8ff")),
            Map.entry("gif", List.of("47494638")),
            Map.entry("webp", List.of("52494646")),
            Map.entry("zip", List.of(ZIP, "504b0506")),
            Map.entry("docx", List.of(ZIP)),
            Map.entry("xlsx", List.of(ZIP)),
            Map.entry("pptx", List.of(ZIP)),
            Map.entry("hwpx", List.of(ZIP)),
            Map.entry("doc", List.of(OLE)),
            Map.entry("xls", List.of(OLE)),
            Map.entry("ppt", List.of(OLE)),
            Map.entry("hwp", List.of(OLE)));

    private FileSignatures() {
    }

    /**
     * 앞부분이 확장자와 맞는지 확인한다.
     *
     * @param extension 소문자 확장자
     * @param head      파일의 앞부분
     * @return 맞거나 검사하지 않는 형식이면 {@code true}
     */
    static boolean matches(String extension, byte[] head) {
        List<String> signatures = SIGNATURES.get(extension);
        String hex = HexFormat.of().formatHex(head);
        return signatures == null || signatures.stream().anyMatch(hex::startsWith);
    }
}
