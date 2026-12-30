package io.github.commanea.cmdbserver;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * cmdb-server 프로젝트의 시작 클래스.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
@EnableAsync
public class CmdbServerApplication {

    /**
     * 애플리케이션을 실행한다.
     *
     * @param args 명령줄 인자
     */
    public static void main(String[] args) {
        SpringApplication.run(CmdbServerApplication.class, args);
    }

    /**
     * 지금 시각을 알려 주는 시계. 테스트에서 시간을 바꿀 수 있도록 빈으로 둔다.
     *
     * @return UTC 시계
     */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
