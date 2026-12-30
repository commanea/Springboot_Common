package io.github.commanea.cmdbserver;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.context.annotation.Primary;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

/** 메일을 보내는 대신 모아 둔다. */
@Component
@Primary
public class CapturedMails extends JavaMailSenderImpl {

    private final List<SimpleMailMessage> messages = new CopyOnWriteArrayList<>();

    @Override
    public void send(SimpleMailMessage... mails) {
        messages.addAll(List.of(mails));
    }

    @Override
    public void send(SimpleMailMessage mail) {
        messages.add(mail);
    }

    /**
     * 받는 사람에게 온 메일을 찾는다.
     *
     * @param to      주소
     * @param subject 제목에 든 글
     * @return 메일의 내용
     */
    public List<String> find(String to, String subject) {
        return messages.stream()
                .filter(mail -> List.of(mail.getTo()).contains(to) && mail.getSubject().contains(subject))
                .map(SimpleMailMessage::getText).toList();
    }
}
