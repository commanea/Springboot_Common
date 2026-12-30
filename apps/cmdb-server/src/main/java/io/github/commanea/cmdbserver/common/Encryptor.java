package io.github.commanea.cmdbserver.common;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** DB에 그대로 둘 수 없는 값을 AES-256-GCM으로 암호화한다. 값이 바뀌었거나 다른 주인의 것이면 풀리지 않는다. */
public final class Encryptor {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKey key;
    private final SecureRandom random = new SecureRandom();

    /**
     * 만든다.
     *
     * @param passphrase 충분히 긴 임의 문자열
     */
    public Encryptor(String passphrase) {
        this.key = new SecretKeySpec(Hashes.newDigest().digest(passphrase.getBytes(StandardCharsets.UTF_8)), "AES");
    }

    /**
     * 암호화한다.
     *
     * @param plain 원래 값
     * @param owner 값의 주인. 풀 때 같은 값을 넘겨야 한다
     * @return Base64로 적은 암호문
     */
    public String encrypt(byte[] plain, String owner) {
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        byte[] encrypted = run(Cipher.ENCRYPT_MODE, iv, plain, owner);
        return Base64.getEncoder()
                .encodeToString(ByteBuffer.allocate(iv.length + encrypted.length).put(iv).put(encrypted).array());
    }

    /**
     * 암호를 푼다.
     *
     * @param cipherText {@link #encrypt}의 결과
     * @param owner      값의 주인
     * @return 원래 값
     * @throws IllegalStateException 키나 주인이 다르거나 값이 바뀐 경우
     */
    public byte[] decrypt(String cipherText, String owner) {
        ByteBuffer buffer = ByteBuffer.wrap(Base64.getDecoder().decode(cipherText));
        byte[] iv = new byte[IV_BYTES];
        buffer.get(iv);
        byte[] encrypted = new byte[buffer.remaining()];
        buffer.get(encrypted);
        return run(Cipher.DECRYPT_MODE, iv, encrypted, owner);
    }

    private byte[] run(int mode, byte[] iv, byte[] input, String owner) {
        try {
            Cipher cipher = Cipher.getInstance(ALGORITHM);
            cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, iv));
            cipher.updateAAD(owner.getBytes(StandardCharsets.UTF_8));
            return cipher.doFinal(input);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("암호화하거나 풀지 못했습니다. CMDB_ENCRYPTION_KEY가 바뀌었는지 확인해 주세요.", e);
        }
    }
}
