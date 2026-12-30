package io.github.commanea.cmdbserver.auth;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.commanea.cmdbserver.common.Base32;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** RFC의 예제 값으로 확인하는 일회용 코드의 테스트. */
class TotpTests {

    private static final byte[] SECRET = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @ParameterizedTest
    @CsvSource({"59, 287082", "1111111109, 081804", "1234567890, 005924", "2000000000, 279037"})
    void RFC_6238의_예제와_같다(long seconds, String code) {
        assertThat(Totp.code(SECRET, seconds / 30)).isEqualTo(code);
    }

    @Test
    void 앞뒤_구간의_코드까지만_받는다() {
        String code = Totp.code(SECRET, 100);
        assertThat(Totp.findStep(SECRET, code, Instant.ofEpochSecond(101 * 30))).hasValue(100);
        assertThat(Totp.findStep(SECRET, code, Instant.ofEpochSecond(102 * 30))).isEmpty();
    }

    @Test
    void Base32로_적는다() {
        assertThat(Base32.encode("foobar".getBytes(StandardCharsets.US_ASCII))).isEqualTo("MZXW6YTBOI");
        assertThat(Base32.encode(SECRET)).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
    }
}
