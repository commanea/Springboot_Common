package io.github.commanea.cmdbserver.dashboard;

import java.time.ZoneId;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 알림의 설정. 메일을 보내는 때는 {@code cmdb.alert.cron}에 둔다.
 *
 * @param timeZone 오늘이 며칠인지 정하는 시간대
 */
@ConfigurationProperties("cmdb.alert")
record AlertProperties(ZoneId timeZone) {
}
