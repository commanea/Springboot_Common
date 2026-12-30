package io.github.commanea.cmdbserver.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import org.junit.jupiter.api.Test;

/** 암호화의 테스트. */
class EncryptorTests {

    private final Encryptor encryptor = new Encryptor("one");

    @Test
    void 키와_주인이_같아야_풀린다() {
        String cipher = encryptor.encrypt(new byte[] {1, 2, 3}, "me");
        assertThat(encryptor.decrypt(cipher, "me")).containsExactly(1, 2, 3);
        assertThat(encryptor.encrypt(new byte[] {1, 2, 3}, "me")).isNotEqualTo(cipher);
        assertThatIllegalStateException().isThrownBy(() -> encryptor.decrypt(cipher, "other"));
        assertThatIllegalStateException().isThrownBy(() -> new Encryptor("two").decrypt(cipher, "me"));
    }
}
