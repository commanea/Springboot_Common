package io.github.commanea.cmdbserver.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.commanea.cmdbserver.common.database.DatabaseType;
import org.junit.jupiter.api.Test;

/** {@link DatabaseType}과 공통 도구의 테스트. */
class DatabaseTypeTests {

    @Test
    void 접속_주소로_DB를_알아낸다() {
        assertThat(DatabaseType.fromUrl("jdbc:h2:file:./data/cmdb")).isEqualTo(DatabaseType.H2);
        assertThat(DatabaseType.fromUrl("jdbc:mariadb://db:3306/cmdb")).isEqualTo(DatabaseType.MARIADB);
        assertThat(DatabaseType.fromUrl("jdbc:oracle:thin:@//db:1521/X")).isEqualTo(DatabaseType.ORACLE);
        assertThat(DatabaseType.fromUrl("jdbc:postgresql://db/cmdb")).isEqualTo(DatabaseType.POSTGRESQL);
    }

    @Test
    void 지원하지_않는_DB는_주소를_드러내지_않고_거부한다() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> DatabaseType.fromUrl("jdbc:sqlserver://db;password=secret"))
                .withMessageNotContaining("secret");
    }

    @Test
    void 검색어의_와일드카드를_막는다() {
        assertThat(LikePattern.contains(" A%b_c! ")).isEqualTo("%a!%b!_c!!%");
        assertThat(LikePattern.contains("  ")).isNull();
    }

    @Test
    void ID는_시간순의_UUIDv7이다() {
        assertThat(Ids.next()).matches("[0-9a-f]{8}-[0-9a-f]{4}-7[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    }
}
