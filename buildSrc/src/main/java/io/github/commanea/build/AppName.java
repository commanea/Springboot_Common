package io.github.commanea.build;

import java.util.Arrays;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.lang.model.SourceVersion;

/**
 * 새 프로젝트의 이름. 폴더 이름에서 패키지와 클래스 이름을 만들어 낸다.
 *
 * @param value 소문자, 숫자, 하이픈으로 이루어진 이름 (예: {@code my-shop})
 */
public record AppName(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z][a-z0-9]*(-[a-z0-9]+)*");

    /** 공통 모듈이 이미 사용하는 패키지 이름. */
    private static final String RESERVED = "common";

    /**
     * 이름의 형식을 검사한다.
     *
     * @throws IllegalArgumentException 이름이 형식에 맞지 않거나 패키지 이름으로 쓸 수 없는 경우
     */
    public AppName {
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException(
                    "프로젝트 이름은 영문 소문자로 시작하고 소문자, 숫자, 하이픈만 쓸 수 있습니다: " + value);
        }
        String segment = value.replace("-", "");
        if (RESERVED.equals(segment) || !SourceVersion.isName(segment)) {
            throw new IllegalArgumentException("패키지 이름으로 쓸 수 없는 프로젝트 이름입니다: " + value);
        }
    }

    /**
     * 하이픈을 뺀 패키지 이름을 돌려준다.
     *
     * @return 패키지의 마지막 이름 (예: {@code myshop})
     */
    public String packageSegment() {
        return value.replace("-", "");
    }

    /**
     * 시작 클래스의 이름을 돌려준다.
     *
     * @return 클래스 이름 (예: {@code MyShopApplication})
     */
    public String applicationClass() {
        return Arrays.stream(value.split("-"))
                .map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1))
                .collect(Collectors.joining("", "", "Application"));
    }
}
