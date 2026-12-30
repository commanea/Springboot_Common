package io.github.commanea.cmdbserver.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 메일 설정. 메일 서버의 주소는 {@code spring.mail}에 둔다.
 *
 * @param from      보내는 사람의 주소
 * @param publicUrl 사용자가 접속하는 화면의 주소. 메일에 넣는 링크를 만든다
 */
@ConfigurationProperties("cmdb.mail")
record MailProperties(String from, String publicUrl) {
}
