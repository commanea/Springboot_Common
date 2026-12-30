package io.github.commanea.cmdbserver.file;

import io.github.commanea.cmdbserver.access.AccessGuard;
import io.github.commanea.cmdbserver.access.Action;
import io.github.commanea.cmdbserver.access.CurrentUserProvider;
import io.github.commanea.cmdbserver.common.Hashes;
import io.github.commanea.cmdbserver.common.Ids;
import io.github.commanea.cmdbserver.common.error.ApiException;
import io.github.commanea.cmdbserver.common.error.ErrorCode;
import io.github.commanea.cmdbserver.schema.CiClass;
import io.github.commanea.cmdbserver.schema.ClassCatalog;
import io.github.commanea.cmdbserver.schema.ClassCatalogLoader;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** 파일을 올리고 받고 객체에 붙인다. */
@Service
public class FileService {

    private static final Logger log = LoggerFactory.getLogger(FileService.class);
    private static final int MAX_NAME_LENGTH = 255;
    private static final int CLEANUP_SIZE = 500;

    private final FileMapper fileMapper;
    private final FileStorage fileStorage;
    private final FileProperties properties;
    private final ClassCatalogLoader catalogLoader;
    private final AccessGuard accessGuard;
    private final CurrentUserProvider currentUserProvider;
    private final ObjectProvider<FileReadRule> readRules;
    private final Clock clock;

    /** {@code readRules}는 객체를 읽는 빈이 다시 이 서비스를 쓰므로 필요할 때 찾는다. */
    FileService(FileMapper fileMapper, FileStorage fileStorage, FileProperties properties,
            ClassCatalogLoader catalogLoader, AccessGuard accessGuard, CurrentUserProvider currentUserProvider,
            ObjectProvider<FileReadRule> readRules, Clock clock) {
        this.fileMapper = fileMapper;
        this.fileStorage = fileStorage;
        this.properties = properties;
        this.catalogLoader = catalogLoader;
        this.accessGuard = accessGuard;
        this.currentUserProvider = currentUserProvider;
        this.readRules = readRules;
        this.clock = clock;
    }

    /**
     * 내려받을 파일.
     *
     * @param file    파일 정보
     * @param content 내용
     */
    public record Download(StoredFile file, Resource content) {
    }

    /**
     * 파일을 올린다. 객체에 붙이기 전에는 올린 사람만 쓸 수 있다.
     *
     * @param upload 올린 파일
     * @return 파일 정보
     */
    public StoredFile upload(MultipartFile upload) {
        String userId = currentUserProvider.require().id();
        String name = cleanName(upload.getOriginalFilename());
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (upload.isEmpty()) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "빈 파일은 올릴 수 없습니다.");
        }
        if (!name.contains(".") || !properties.allowedExtensions().contains(extension)) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "올릴 수 없는 형식의 파일입니다.");
        }
        String id = Ids.next();
        String key = id.substring(0, 2) + id.substring(34) + "/" + id;
        try {
            if (!FileSignatures.matches(extension, head(upload))) {
                throw new ApiException(ErrorCode.INVALID_REQUEST, "파일의 내용이 확장자와 맞지 않습니다.");
            }
            MessageDigest digest = Hashes.newDigest();
            try (InputStream content = new DigestInputStream(upload.getInputStream(), digest)) {
                fileStorage.save(key, content);
            }
            // 브라우저가 보낸 형식은 믿지 않고 확장자로 정한다.
            String contentType = MediaTypeFactory.getMediaType(name)
                    .orElse(MediaType.APPLICATION_OCTET_STREAM).toString();
            StoredFile file = new StoredFile(id, name, contentType, upload.getSize(),
                    HexFormat.of().formatHex(digest.digest()), key, null, clock.instant(), userId);
            fileMapper.insert(file);
            return file;
        } catch (IOException e) {
            throw new UncheckedIOException("파일을 저장하지 못했습니다.", e);
        }
    }

    /**
     * 파일을 내려받는다. 붙은 객체를 볼 수 있거나, 아직 붙지 않았으면 올린 사람이어야 한다.
     *
     * @param id 파일 ID
     * @return 파일
     */
    @Transactional(readOnly = true)
    public Download download(String id) {
        StoredFile file = fileMapper.findById(id).orElseThrow(ApiException::notFound);
        if (file.objectId() == null) {
            if (!file.createdBy().equals(currentUserProvider.require().id())) {
                throw ApiException.notFound();
            }
        } else {
            String classId = fileMapper.findOwnerClassId(id).orElseThrow(ApiException::notFound);
            ClassCatalog catalog = catalogLoader.load();
            CiClass owner = catalog.byId(classId);
            if (readRules.stream().noneMatch(rule -> rule.canRead(owner.code(), file.objectId()))) {
                accessGuard.require(owner, Action.READ);
                requireFields(catalog, owner, fileMapper.findFieldIds(id));
            }
        }
        return new Download(file, fileStorage.load(file.storageKey()));
    }

    /**
     * 본인이 올린 파일을 객체에 붙인다. 부르는 쪽의 트랜잭션이 되돌려지면 함께 취소된다.
     *
     * @param id       파일 ID
     * @param objectId 객체 ID
     * @return 붙였으면 {@code true}. 남이 올렸거나 이미 붙은 파일이면 {@code false}
     */
    @Transactional
    public boolean attach(String id, String objectId) {
        return fileMapper.attach(id, objectId, currentUserProvider.require().id()) == 1;
    }

    /**
     * 객체에서 빠진 파일을 떼어 낸다. 내용은 정리 작업이 나중에 지운다.
     *
     * @param objectId 객체 ID
     * @param keep     남겨 둘 파일의 ID
     */
    @Transactional
    public void detachExcept(String objectId, Set<String> keep) {
        fileMapper.detachExcept(objectId, keep, clock.instant());
    }

    /**
     * 객체에서 떨어졌지만 아직 남아 있는 파일인지 확인한다.
     *
     * @param id       파일 ID
     * @param objectId 붙어 있던 객체의 ID
     * @return 그 객체에 다시 붙일 수 있으면 {@code true}
     */
    @Transactional(readOnly = true)
    public boolean isDetachedFrom(String id, String objectId) {
        return fileMapper.countDetachedFrom(id, objectId) == 1;
    }

    /** 오랫동안 객체에 붙지 않은 파일을 지운다. */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    public void deleteOrphans() {
        Instant now = clock.instant();
        for (StoredFile file : fileMapper.findOrphans(now.minus(properties.orphanTtl()),
                now.minus(properties.detachedTtl()), CLEANUP_SIZE)) {
            // 그 사이 객체에 붙은 파일은 지워지지 않는다.
            if (fileMapper.deleteOrphan(file.id()) == 1) {
                try {
                    fileStorage.delete(file.storageKey());
                } catch (IOException e) {
                    log.warn("파일의 내용을 지우지 못했습니다: {}", file.storageKey(), e);
                }
            }
        }
    }

    /** 제한한 항목의 첨부는 그 항목을 볼 수 있어야 받는다. */
    private void requireFields(ClassCatalog catalog, CiClass owner, List<String> fieldIds) {
        if (catalog.fields(owner).stream().filter(field -> fieldIds.contains(field.id()))
                .anyMatch(field -> !accessGuard.can(field, Action.READ))) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    private static byte[] head(MultipartFile upload) throws IOException {
        try (InputStream content = upload.getInputStream()) {
            return content.readNBytes(FileSignatures.LENGTH);
        }
    }

    /** 경로와 제어 문자를 지우고, 너무 긴 이름은 확장자가 남도록 앞을 자른다. */
    private static String cleanName(String original) {
        String name = original == null ? "" : original;
        name = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1)
                .replaceAll("\\p{Cntrl}", "").strip();
        return name.length() > MAX_NAME_LENGTH ? name.substring(name.length() - MAX_NAME_LENGTH) : name;
    }
}
