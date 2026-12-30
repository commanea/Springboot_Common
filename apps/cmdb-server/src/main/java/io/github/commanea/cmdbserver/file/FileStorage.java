package io.github.commanea.cmdbserver.file;

import java.io.IOException;
import java.io.InputStream;
import org.springframework.core.io.Resource;

/** 파일의 내용을 두는 곳. 클라우드 저장소를 쓰려면 이 인터페이스를 구현한다. */
public interface FileStorage {

    /**
     * 내용을 저장한다.
     *
     * @param key     저장할 이름
     * @param content 내용
     * @throws IOException 저장하지 못한 경우
     */
    void save(String key, InputStream content) throws IOException;

    /**
     * 내용을 읽는다.
     *
     * @param key 저장한 이름
     * @return 내용
     */
    Resource load(String key);

    /**
     * 내용을 지운다. 없으면 아무것도 하지 않는다.
     *
     * @param key 저장한 이름
     * @throws IOException 지우지 못한 경우
     */
    void delete(String key) throws IOException;
}
