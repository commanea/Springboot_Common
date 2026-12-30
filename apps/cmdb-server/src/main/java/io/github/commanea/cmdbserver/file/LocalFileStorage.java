package io.github.commanea.cmdbserver.file;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/** 서버의 폴더에 파일을 둔다. 서버가 여러 대이면 모두 볼 수 있는 폴더를 써야 한다. */
@Component
class LocalFileStorage implements FileStorage {

    private final Path root;

    LocalFileStorage(FileProperties properties) {
        this.root = properties.directory().toAbsolutePath().normalize();
    }

    @Override
    public void save(String key, InputStream content) throws IOException {
        Path path = resolve(key);
        Files.createDirectories(path.getParent());
        Files.copy(content, path);
    }

    @Override
    public Resource load(String key) {
        return new FileSystemResource(resolve(key));
    }

    @Override
    public void delete(String key) throws IOException {
        Files.deleteIfExists(resolve(key));
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("저장 폴더를 벗어난 경로입니다.");
        }
        return path;
    }
}
