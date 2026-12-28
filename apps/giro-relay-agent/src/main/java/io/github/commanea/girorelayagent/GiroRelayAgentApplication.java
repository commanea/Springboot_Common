package io.github.commanea.girorelayagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * giro-relay-agent 프로젝트의 시작 클래스.
 */
@SpringBootApplication
public class GiroRelayAgentApplication {

    /**
     * 애플리케이션을 실행한다.
     *
     * @param args 명령줄 인자
     */
    public static void main(String[] args) {
        SpringApplication.run(GiroRelayAgentApplication.class, args);
    }
}
