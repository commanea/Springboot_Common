import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.lang.model.SourceVersion;

/**
 * 템플릿으로 {@code apps} 폴더에 새 스프링부트 프로젝트를 만들고 {@code apps/pom.xml}에 등록하는 도구.
 *
 * <p>저장소의 최상위 폴더에서 {@code ./new-app my-shop 8081}처럼 실행한다. JDK 17은 소스 파일을 운영체제 인코딩으로
 * 읽으므로, 실행 스크립트가 {@code file.encoding}을 UTF-8로 지정한다.
 */
public final class NewApp {

    private static final String BASE_PACKAGE = "io.github.commanea";
    private static final String DEFAULT_PORT = "8080";
    private static final String MODULES_END = "    </modules>";

    /** 프로젝트가 혼자서도 동작하도록 저장소에서 복사해 넣는 파일과 폴더. */
    private static final List<String> SHARED_FILES = List.of(
            ".claude", ".mcp.json", ".mvn", "mvnw", "mvnw.cmd", ".gitignore", ".gitattributes");

    /** 복사하지 않는 Claude Code의 개인 설정. */
    private static final Set<String> PERSONAL_FILES = Set.of("settings.local.json", "worktrees");

    private final Path repository;
    private final Path appsDirectory;
    private final Path templateDirectory;

    /**
     * 저장소 위치를 받아 도구를 만든다.
     *
     * @param repository 저장소의 최상위 폴더
     */
    NewApp(Path repository) {
        this.repository = repository;
        this.appsDirectory = repository.resolve("apps");
        this.templateDirectory = repository.resolve("tools/app-template");
    }

    /**
     * 명령줄에서 프로젝트를 만든다.
     *
     * @param args 프로젝트 이름과 서버 포트. 포트를 빼면 8080을 쓴다
     */
    public static void main(String[] args) {
        PrintStream out = console(FileDescriptor.out);
        PrintStream err = console(FileDescriptor.err);
        if (args.length < 1 || args.length > 2) {
            err.println("사용법: ./new-app <프로젝트 이름> [포트]");
            System.exit(2);
        }
        try {
            AppName name = new AppName(args[0]);
            Port port = new Port(args.length == 2 ? args[1] : DEFAULT_PORT);
            new NewApp(Path.of("")).create(name, port);
            out.printf("apps/%s 프로젝트를 만들었습니다.%n실행: cd apps/%s 다음에 ./mvnw spring-boot:run%n",
                    name.value(), name.value());
        } catch (IllegalArgumentException | IOException e) {
            err.println("프로젝트를 만들지 못했습니다. " + e.getMessage());
            System.exit(1);
        }
    }

    /**
     * 터미널의 인코딩으로 글자를 출력하는 스트림을 만든다.
     *
     * @param descriptor 표준 출력 또는 표준 오류
     * @return 출력 스트림
     */
    private static PrintStream console(FileDescriptor descriptor) {
        // stdout.encoding은 JDK 19부터 있으므로 없으면 JDK 17의 native.encoding을 쓴다.
        String encoding = System.getProperty("stdout.encoding", System.getProperty("native.encoding"));
        return new PrintStream(new FileOutputStream(descriptor), true, Charset.forName(encoding));
    }

    /**
     * 프로젝트 파일을 만들고 빌드에 등록한다. 같은 이름의 폴더가 있으면 아무것도 바꾸지 않는다.
     *
     * @param name 프로젝트 이름
     * @param port 서버 포트
     * @throws IOException 파일을 읽거나 쓰지 못한 경우
     */
    void create(AppName name, Port port) throws IOException {
        Path appsPom = appsDirectory.resolve("pom.xml");
        if (!Files.isRegularFile(appsPom)) {
            throw new IOException("저장소의 최상위 폴더에서 실행해 주세요.");
        }
        Path root = appsDirectory.resolve(name.value());
        if (Files.exists(root)) {
            throw new IllegalArgumentException("이미 있는 프로젝트입니다: apps/" + name.value());
        }
        String registeredPom = register(Files.readString(appsPom), name);

        String packageName = BASE_PACKAGE + "." + name.packageSegment();
        String packagePath = packageName.replace('.', '/');
        String className = name.applicationClass();
        Map<String, String> values = Map.of(
                "@name@", name.value(),
                "@port@", port.value(),
                "@package@", packageName,
                "@class@", className);

        write("pom.xml", root.resolve("pom.xml"), values);
        write("CLAUDE.md", root.resolve("CLAUDE.md"), values);
        write("README.md", root.resolve("README.md"), values);
        write("application.yml", root.resolve("src/main/resources/application.yml"), values);
        write("Application.java",
                root.resolve("src/main/java/" + packagePath + "/" + className + ".java"), values);
        write("ApplicationTests.java",
                root.resolve("src/test/java/" + packagePath + "/" + className + "Tests.java"), values);
        for (String shared : SHARED_FILES) {
            copy(repository.resolve(shared), root.resolve(shared));
        }
        Files.writeString(appsPom, registeredPom);
    }

    /**
     * 파일이나 폴더를 실행 권한까지 그대로 복사한다. 개인 설정은 뺀다.
     *
     * @param source 원본
     * @param target 복사할 위치
     * @throws IOException 복사하지 못한 경우
     */
    private static void copy(Path source, Path target) throws IOException {
        if (PERSONAL_FILES.contains(source.getFileName().toString())) {
            return;
        }
        Files.copy(source, target, StandardCopyOption.COPY_ATTRIBUTES);
        if (Files.isDirectory(source)) {
            try (DirectoryStream<Path> children = Files.newDirectoryStream(source)) {
                for (Path child : children) {
                    copy(child, target.resolve(child.getFileName()));
                }
            }
        }
    }

    private static String register(String pom, AppName name) throws IOException {
        int end = pom.indexOf(MODULES_END);
        if (end < 0) {
            throw new IOException("apps/pom.xml에서 </modules>를 찾을 수 없습니다.");
        }
        String lineEnding = pom.contains("\r\n") ? "\r\n" : "\n";
        return pom.substring(0, end)
                + "        <module>" + name.value() + "</module>" + lineEnding
                + pom.substring(end);
    }

    private void write(String template, Path target, Map<String, String> values) throws IOException {
        String content = Files.readString(templateDirectory.resolve(template + ".template"));
        for (Map.Entry<String, String> entry : values.entrySet()) {
            content = content.replace(entry.getKey(), entry.getValue());
        }
        Files.createDirectories(target.getParent());
        Files.writeString(target, content);
    }

    /**
     * 새 프로젝트의 이름. 폴더 이름에서 패키지와 클래스 이름을 만들어 낸다.
     *
     * @param value 소문자, 숫자, 하이픈으로 이루어진 이름 (예: {@code my-shop})
     */
    record AppName(String value) {

        private static final Pattern FORMAT = Pattern.compile("[a-z][a-z0-9]*(-[a-z0-9]+)*");

        /** 모듈 이름으로 이미 쓰이거나 .gitignore가 제외하는 폴더 이름. */
        private static final Set<String> RESERVED = Set.of(
                "common", "apps", "springboot-common", "target", "out", "bin");

        /**
         * 이름의 형식을 검사한다.
         *
         * @throws IllegalArgumentException 이름이 형식에 맞지 않거나 이미 쓰이는 경우
         */
        AppName {
            if (!FORMAT.matcher(value).matches()) {
                throw new IllegalArgumentException(
                        "이름은 영문 소문자로 시작하고 소문자, 숫자, 하이픈만 쓸 수 있습니다: " + value);
            }
            if (RESERVED.contains(value) || !SourceVersion.isName(value.replace("-", ""))) {
                throw new IllegalArgumentException("프로젝트 이름으로 쓸 수 없는 이름입니다: " + value);
            }
        }

        /**
         * 하이픈을 뺀 패키지 이름을 돌려준다.
         *
         * @return 패키지의 마지막 이름 (예: {@code myshop})
         */
        String packageSegment() {
            return value.replace("-", "");
        }

        /**
         * 시작 클래스의 이름을 돌려준다.
         *
         * @return 클래스 이름 (예: {@code MyShopApplication})
         */
        String applicationClass() {
            return Arrays.stream(value.split("-"))
                    .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                    .collect(Collectors.joining("", "", "Application"));
        }
    }

    /**
     * 서버 포트.
     *
     * @param value 0에서 65535 사이의 숫자
     */
    record Port(String value) {

        /**
         * 포트의 범위를 검사한다.
         *
         * @throws IllegalArgumentException 포트가 범위를 벗어난 경우
         */
        Port {
            if (!value.matches("[0-9]{1,5}") || Integer.parseInt(value) > 65535) {
                throw new IllegalArgumentException("포트는 0에서 65535 사이의 숫자여야 합니다: " + value);
            }
        }
    }
}
