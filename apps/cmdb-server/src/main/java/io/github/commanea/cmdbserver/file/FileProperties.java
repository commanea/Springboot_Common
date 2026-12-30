package io.github.commanea.cmdbserver.file;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 파일 설정.
 *
 * @param directory         저장할 폴더
 * @param allowedExtensions 올릴 수 있는 확장자. 소문자로 적는다
 * @param orphanTtl         객체에 붙지 않은 파일을 지우기까지의 시간
 * @param detachedTtl       객체에서 떨어진 파일을 남겨 두는 기간
 */
@Validated
@ConfigurationProperties("cmdb.file")
record FileProperties(@NotNull Path directory, @NotEmpty Set<String> allowedExtensions, @NotNull Duration orphanTtl,
        @NotNull Duration detachedTtl) {
}
