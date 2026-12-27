package com.studenttimemanage.account.crypto;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 口令哈希：PBKDF2-HMAC-SHA256。格式 {@code pbkdf2$<iter>$<salt>$<hash>}，迭代次数随密文存放。
 * pepper 为服务端固定秘密，参与派生但不落密文、不记日志；口令不落明文、不可逆；登录失败不区分「用户不存在 / 口令错误」。
 */
@Component
public class PasswordHasher {

    private static final int DEFAULT_ITERATIONS = 310_000;
    private static final String PREFIX = "pbkdf2";
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final String pepper;
    private final int iterations;

    public PasswordHasher(@Value("${smtm.crypto.pepper:}") String pepper,
                          @Value("${smtm.crypto.pbkdf2-iterations:310000}") int iterations) {
        this.pepper = pepper == null ? "" : pepper;
        this.iterations = iterations > 0 ? iterations : DEFAULT_ITERATIONS;
    }

    public String hash(String rawPassword) {
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new IllegalArgumentException("口令不能为空");
        }
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        byte[] hash = derive(rawPassword, salt, iterations);
        return PREFIX + "$" + iterations + "$" + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    /**
     * 校验口令。密文格式非法或算法不支持时返回 false，不抛异常，避免信息泄露。
     */
    public boolean matches(String rawPassword, String stored) {
        if (rawPassword == null || stored == null || stored.isBlank()) {
            return false;
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            byte[] actual = derive(rawPassword, salt, iterations);
            return MessageDigest.isEqual(expected, actual);
        } catch (RuntimeException ex) {
            return false;
        }
    }

    private byte[] derive(String rawPassword, byte[] salt, int iterations) {
        char[] password = (rawPassword + pepper).toCharArray();
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec)
                    .getEncoded();
        } catch (Exception ex) {
            throw new IllegalStateException("口令哈希失败", ex);
        } finally {
            spec.clearPassword();
        }
    }
}
