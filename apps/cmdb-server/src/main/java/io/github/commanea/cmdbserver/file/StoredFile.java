package io.github.commanea.cmdbserver.file;

import java.time.Instant;

/**
 * 올린 파일의 정보.
 *
 * @param id           ID
 * @param originalName 올릴 때의 이름
 * @param contentType  형식
 * @param byteSize     크기
 * @param sha256       내용의 해시
 * @param storageKey   저장소에서의 이름
 * @param objectId     붙은 객체. 아직 없으면 {@code null}
 * @param createdAt    올린 시각
 * @param createdBy    올린 사람
 */
public record StoredFile(String id, String originalName, String contentType, long byteSize, String sha256,
        String storageKey, String objectId, Instant createdAt, String createdBy) {
}
