package io.github.commanea.cmdbserver.mail;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/** 메일을 보낸다. 메일 서버를 설정하지 않으면 쓰지 않는다. */
@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final JavaMailSender sender;
    private final MailProperties properties;
    private final MeterRegistry meterRegistry;

    MailService(ObjectProvider<JavaMailSender> sender, @Value("${spring.mail.host:}") String host,
            MailProperties properties, MeterRegistry meterRegistry) {
        this.sender = host.isBlank() ? null : sender.getIfAvailable();
        this.properties = properties;
        this.meterRegistry = meterRegistry;
        if (this.sender != null && (isBlank(properties.from()) || isBlank(properties.publicUrl()))) {
            throw new IllegalStateException("메일을 쓰려면 CMDB_MAIL_FROM과 CMDB_PUBLIC_URL도 지정해 주세요.");
        }
        if (this.sender != null) {
            // 0부터 보여야 첫 실패도 늘어난 것으로 계산되어 알림이 온다.
            counter("success");
            counter("failure");
        }
    }

    /**
     * 메일을 쓸 수 있는지 확인한다.
     *
     * @return 메일 서버를 설정했으면 {@code true}
     */
    public boolean isAvailable() {
        return sender != null;
    }

    /**
     * 화면으로 가는 주소를 만든다.
     *
     * @param path 화면의 경로
     * @return 전체 주소
     */
    public String link(String path) {
        return properties.publicUrl().replaceAll("/+$", "") + path;
    }

    /**
     * 글로 된 메일을 보낸다. 실패하면 기록만 남긴다.
     *
     * @param to      받는 사람의 주소
     * @param subject 제목
     * @param text    내용
     */
    public void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.from());
        message.setTo(to);
        message.setSubject("[CMDB] " + subject);
        message.setText(text);
        try {
            sender.send(message);
            counter("success").increment();
        } catch (MailException e) {
            counter("failure").increment();
            log.error("메일을 보내지 못했습니다: {}", NestedExceptionUtils.getMostSpecificCause(e).toString());
        }
    }

    private Counter counter(String result) {
        return meterRegistry.counter("cmdb.mail", "result", result);
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }
}
