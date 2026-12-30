package io.github.commanea.cmdbserver.excel;

import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.dhatim.fastexcel.reader.ReadableWorkbook;
import org.dhatim.fastexcel.reader.Row;
import org.springframework.web.multipart.MultipartFile;

/** 올린 엑셀 파일에서 첫 번째 시트의 행을 읽는다. 믿을 수 없는 파일이므로 크기를 먼저 확인한다. */
final class ExcelSheet {

    private static final long MAX_UNZIPPED = 100L * 1024 * 1024;
    private static final int MAX_ENTRIES = 1000;

    private ExcelSheet() {
    }

    /**
     * 행을 읽는다.
     *
     * @param file    올린 파일
     * @param maxRows 제목을 포함해 읽을 수 있는 행의 수
     * @return 비어 있지 않은 행
     */
    static List<Row> read(MultipartFile file, int maxRows) {
        try {
            byte[] content = file.getBytes();
            checkSize(content);
            try (ReadableWorkbook workbook = new ReadableWorkbook(new ByteArrayInputStream(content));
                    Stream<Row> stream = workbook.getFirstSheet().openStream()) {
                List<Row> rows = stream.filter(row -> row.getFirstNonEmptyCell().isPresent()).limit(maxRows + 1L)
                        .toList();
                if (rows.size() > maxRows) {
                    throw new ApiException(ErrorCode.INVALID_REQUEST, (maxRows - 1) + "행까지 가져올 수 있습니다.");
                }
                return rows;
            }
        } catch (ApiException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "읽을 수 없는 파일입니다. xlsx 파일인지 확인해 주세요.");
        }
    }

    /** 작은 파일이 풀면 메모리를 다 쓰는 크기로 커지는 공격을 막는다. 엑셀을 읽는 라이브러리와 같은 방법으로 압축을 푼다. */
    private static void checkSize(byte[] content) throws IOException {
        byte[] buffer = new byte[8192];
        long total = 0;
        int count = 0;
        try (ZipFile zip = ZipFile.builder().setByteArray(content).get()) {
            for (ZipArchiveEntry entry : Collections.list(zip.getEntries())) {
                try (InputStream stream = zip.getInputStream(entry)) {
                    for (int read = stream.read(buffer); read >= 0; read = stream.read(buffer)) {
                        total += read;
                        requireSmall(total <= MAX_UNZIPPED);
                    }
                }
                count++;
                requireSmall(count <= MAX_ENTRIES);
            }
        }
    }

    private static void requireSmall(boolean small) {
        if (!small) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "내용이 너무 큰 파일입니다. 나누어 올려 주세요.");
        }
    }
}
