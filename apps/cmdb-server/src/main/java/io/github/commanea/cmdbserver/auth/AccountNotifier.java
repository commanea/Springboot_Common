package io.github.commanea.cmdbserver.auth;

import io.github.commanea.cmdbserver.mail.MailService;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/** 계정에 일어난 일을 본인의 이메일로 알린다. 저장이 끝난 뒤에 따로 보내므로 메일이 늦거나 실패해도 영향이 없다. */
@Component
class AccountNotifier {

    private final AccountMapper accountMapper;
    private final MailService mailService;

    AccountNotifier(AccountMapper accountMapper, MailService mailService) {
        this.accountMapper = accountMapper;
        this.mailService = mailService;
    }

    /**
     * 메일을 보낸다. 메일을 설정하지 않았거나 이메일이 없는 사용자이면 아무것도 하지 않는다.
     *
     * @param event 일어난 일
     */
    @Async
    @TransactionalEventListener
    public void notify(AccountEvent event) {
        if (!mailService.isAvailable()) {
            return;
        }
        accountMapper.findEmail(event.userId()).ifPresent(email -> mailService.send(email, event.type().subject(),
                event.type().message() + "\n\n본인이 한 일이 아니면 바로 관리자에게 알려 주세요."));
    }
}
