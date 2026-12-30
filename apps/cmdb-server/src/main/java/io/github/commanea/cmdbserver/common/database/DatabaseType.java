package io.github.commanea.cmdbserver.common.database;

import java.util.Arrays;
import java.util.Map;

/** 지원하는 DB와 그 차이. 마이그레이션 SQL의 치환자를 DB에 맞는 자료형으로 바꾼다. */
public enum DatabaseType {

    /** 설치 없이 쓰는 개발용 DB. */
    H2("jdbc:h2:", "TIMESTAMP(6)", "CLOB", "", null),
    /** MariaDB. 비교할 때 대소문자를 구분하도록 문자 정렬 방식을 정한다. */
    MARIADB("jdbc:mariadb:", "DATETIME(6)", "LONGTEXT",
            "ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_bin", null),
    /** Oracle. {@code VARCHAR}의 길이를 바이트가 아닌 글자 수로 만든다. */
    ORACLE("jdbc:oracle:", "TIMESTAMP(6)", "CLOB", "", "ALTER SESSION SET NLS_LENGTH_SEMANTICS = CHAR"),
    /** PostgreSQL. */
    POSTGRESQL("jdbc:postgresql:", "TIMESTAMP(6)", "TEXT", "", null);

    private final String urlPrefix;
    private final String timestampType;
    private final String longTextType;
    private final String tableOptions;
    private final String migrationInitSql;

    DatabaseType(String urlPrefix, String timestampType, String longTextType, String tableOptions,
            String migrationInitSql) {
        this.urlPrefix = urlPrefix;
        this.timestampType = timestampType;
        this.longTextType = longTextType;
        this.tableOptions = tableOptions;
        this.migrationInitSql = migrationInitSql;
    }

    /**
     * 접속 주소로 DB의 종류를 알아낸다.
     *
     * @param jdbcUrl 접속 주소
     * @return DB의 종류
     * @throws IllegalArgumentException 지원하지 않는 DB인 경우
     */
    public static DatabaseType fromUrl(String jdbcUrl) {
        return Arrays.stream(values())
                .filter(type -> jdbcUrl.startsWith(type.urlPrefix))
                .findFirst()
                // 주소에 비밀번호가 들어 있을 수 있어 오류에 넣지 않는다.
                .orElseThrow(() -> new IllegalArgumentException(
                        "지원하지 않는 DB입니다. spring.datasource.url에 H2, MariaDB, Oracle, PostgreSQL의 주소를 적어 주세요."));
    }

    /**
     * 마이그레이션 SQL의 치환자를 돌려준다.
     *
     * @return 치환자의 이름과 값
     */
    public Map<String, String> placeholders() {
        return Map.of("ts", timestampType, "clob", longTextType, "opts", tableOptions);
    }

    /**
     * 마이그레이션을 시작할 때 실행할 SQL을 돌려준다.
     *
     * @return SQL. 없으면 {@code null}
     */
    public String migrationInitSql() {
        return migrationInitSql;
    }
}
