package com.moonligh.contract.store;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * 用数据密钥把合同原文和规范文本做成 AES-GCM。没有密钥时不加密。
 */
final class DocumentBodyCipher {

    private static final String PREFIX = "enc1:";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int AES_128 = 16;
    private static final int AES_256 = 32;

    private final byte[] key;
    private final SecureRandom random = new SecureRandom();

    /**
     * @param dataKey 数据密钥。空字符串表示未配置
     */
    DocumentBodyCipher(String dataKey) {
        if (dataKey == null || dataKey.isBlank()) {
            this.key = null;
            return;
        }
        byte[] raw = dataKey.getBytes(StandardCharsets.UTF_8);
        // 只接受 AES 规定的两种长度。
        if (raw.length != AES_128 && raw.length != AES_256) {
            throw new IllegalStateException("数据密钥长度不正确");
        }
        this.key = raw;
    }

    /** 原始字节加上前缀后写入库。 */
    byte[] sealBytes(byte[] plain) {
        byte[] body = seal(plain == null ? new byte[0] : plain);
        byte[] prefix = PREFIX.getBytes(StandardCharsets.UTF_8);
        byte[] out = new byte[prefix.length + body.length];
        System.arraycopy(prefix, 0, out, 0, prefix.length);
        System.arraycopy(body, 0, out, prefix.length, body.length);
        return out;
    }

    /** 规范文本写成带前缀的 Base64。 */
    String sealText(String plain) {
        byte[] body = seal(plain == null ? new byte[0] : plain.getBytes(StandardCharsets.UTF_8));
        return PREFIX + Base64.getEncoder().encodeToString(body);
    }

    /** 解开原始字节。没有前缀的旧数据原样返回。 */
    byte[] openBytes(byte[] stored) {
        if (stored == null || stored.length == 0) {
            return new byte[0];
        }
        byte[] prefix = PREFIX.getBytes(StandardCharsets.UTF_8);
        if (!startsWith(stored, prefix)) {
            return stored;
        }
        requireKey();
        return open(Arrays.copyOfRange(stored, prefix.length, stored.length));
    }

    /** 解开规范文本。没有前缀的旧数据原样返回。 */
    String openText(String stored) {
        if (stored == null || stored.isEmpty()) {
            return "";
        }
        if (!stored.startsWith(PREFIX)) {
            return stored;
        }
        requireKey();
        String payload = stored.substring(PREFIX.length());
        // 先看字符，再解码。坏文本不交给解码器。
        if (!isBase64(payload)) {
            throw new IllegalStateException("正文无法解开");
        }
        return new String(open(Base64.getDecoder().decode(payload)), StandardCharsets.UTF_8);
    }

    private byte[] seal(byte[] plain) {
        requireKey();
        byte[] iv = new byte[IV_BYTES];
        random.nextBytes(iv);
        // 随机初始向量和密文放在一起。
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
            byte[] body = cipher.doFinal(plain);
            byte[] out = new byte[IV_BYTES + body.length];
            System.arraycopy(iv, 0, out, 0, IV_BYTES);
            System.arraycopy(body, 0, out, IV_BYTES, body.length);
            return out;
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("正文无法加密");
        }
    }

    private byte[] open(byte[] stored) {
        if (stored.length <= IV_BYTES) {
            throw new IllegalStateException("正文无法解开");
        }
        byte[] iv = Arrays.copyOfRange(stored, 0, IV_BYTES);
        byte[] body = Arrays.copyOfRange(stored, IV_BYTES, stored.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(body);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("正文无法解开");
        }
    }

    private void requireKey() {
        if (key == null) {
            throw new IllegalStateException("数据密钥未配置");
        }
    }

    private static boolean isBase64(String value) {
        if (value.isEmpty() || value.length() % 4 != 0) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            boolean digit = c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9';
            if (!digit && c != '+' && c != '/' && c != '=') {
                return false;
            }
        }
        return true;
    }

    private static boolean startsWith(byte[] value, byte[] prefix) {
        if (value.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (value[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
