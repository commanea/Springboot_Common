package io.github.commanea.cmdbserver.common.database;

import org.springframework.boot.flyway.autoconfigure.FlywayConfigurationCustomizer;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 설정에 적은 접속 주소에 맞춰 DB별 차이를 적용한다. */
@Configuration(proxyBeanMethods = false)
class DatabaseConfiguration {

    /**
     * 접속 주소로 DB의 종류를 정한다.
     *
     * @param connectionDetails 접속 정보
     * @return DB의 종류
     */
    @Bean
    DatabaseType databaseType(JdbcConnectionDetails connectionDetails) {
        return DatabaseType.fromUrl(connectionDetails.getJdbcUrl());
    }

    /**
     * 마이그레이션 SQL을 DB에 맞춘다.
     *
     * @param databaseType DB의 종류
     * @return Flyway 설정
     */
    @Bean
    FlywayConfigurationCustomizer databaseFlywayCustomizer(DatabaseType databaseType) {
        return configuration -> configuration
                .placeholders(databaseType.placeholders())
                .initSql(databaseType.migrationInitSql());
    }
}
