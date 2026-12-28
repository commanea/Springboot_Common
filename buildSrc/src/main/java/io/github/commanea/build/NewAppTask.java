package io.github.commanea.build;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;
import org.gradle.work.DisableCachingByDefault;

/**
 * 템플릿으로 {@code apps} 폴더에 새 스프링부트 프로젝트를 만드는 태스크.
 */
@DisableCachingByDefault(because = "새 소스 파일을 한 번만 만드는 태스크")
public abstract class NewAppTask extends DefaultTask {

    private static final String TEMPLATE_ROOT = "/app-template/";

    /** 포트의 기본값을 설정한다. */
    public NewAppTask() {
        getPort().convention("8080");
    }

    /**
     * 만들 프로젝트의 이름.
     *
     * @return 이름 속성
     */
    @Input
    @Option(option = "name", description = "프로젝트 이름 (예: my-shop)")
    public abstract Property<String> getAppName();

    /**
     * 프로젝트가 사용할 서버 포트.
     *
     * @return 포트 속성
     */
    @Input
    @Option(option = "port", description = "서버 포트 (기본값 8080)")
    public abstract Property<String> getPort();

    /**
     * 프로젝트 패키지의 앞부분.
     *
     * @return 기본 패키지 속성
     */
    @Input
    public abstract Property<String> getBasePackage();

    /**
     * 프로젝트를 만들 상위 폴더.
     *
     * @return 폴더 속성
     */
    @Internal
    public abstract DirectoryProperty getAppsDirectory();

    /**
     * 프로젝트 파일을 만든다. 같은 이름의 폴더가 있으면 아무것도 바꾸지 않고 실패한다.
     *
     * @throws IOException 파일을 쓰지 못한 경우
     */
    @TaskAction
    public void create() throws IOException {
        AppName name = parseName();
        Path root = getAppsDirectory().get().getAsFile().toPath().resolve(name.value());
        if (Files.exists(root)) {
            throw new GradleException("이미 있는 프로젝트입니다: apps/" + name.value());
        }

        String packageName = getBasePackage().get() + "." + name.packageSegment();
        String packagePath = packageName.replace('.', '/');
        Map<String, String> values = Map.of(
                "@name@", name.value(),
                "@port@", validPort(),
                "@package@", packageName,
                "@class@", name.applicationClass());

        write("build.gradle", root.resolve("build.gradle"), values);
        write("application.yml", root.resolve("src/main/resources/application.yml"), values);
        write("Application.java",
                root.resolve("src/main/java/" + packagePath + "/" + name.applicationClass() + ".java"), values);
        write("ApplicationTests.java",
                root.resolve("src/test/java/" + packagePath + "/" + name.applicationClass() + "Tests.java"), values);

        getLogger().lifecycle("apps/{} 프로젝트를 만들었습니다. 실행: ./gradlew :apps:{}:bootRun",
                name.value(), name.value());
    }

    private AppName parseName() {
        try {
            return new AppName(getAppName().get());
        } catch (IllegalArgumentException e) {
            throw new GradleException(e.getMessage(), e);
        }
    }

    private String validPort() {
        String port = getPort().get();
        if (!port.matches("\\d{1,5}") || Integer.parseInt(port) > 65535) {
            throw new GradleException("포트는 0에서 65535 사이의 숫자여야 합니다: " + port);
        }
        return port;
    }

    private static void write(String template, Path target, Map<String, String> values) throws IOException {
        String content = readTemplate(template);
        for (Map.Entry<String, String> entry : values.entrySet()) {
            content = content.replace(entry.getKey(), entry.getValue());
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
    }

    private static String readTemplate(String name) throws IOException {
        String path = TEMPLATE_ROOT + name + ".template";
        try (InputStream input = NewAppTask.class.getResourceAsStream(path)) {
            if (input == null) {
                throw new IOException("템플릿을 찾을 수 없습니다: " + path);
            }
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
