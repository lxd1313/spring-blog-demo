package com.bit.springblogdemo.common.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link MD5Utils} 单元测试
 */
class MD5UtilsTest {

    @Test
    void encryptAndVerifySuccess() {
        String raw = "123456";
        String first = MD5Utils.encrypt(raw);
        String second = MD5Utils.encrypt(raw);

        assertEquals(64, first.length());
        assertEquals(64, second.length());
        // 随机盐值应使相同明文生成不同密文
        assertNotEquals(first, second);

        assertTrue(MD5Utils.verify(raw, first));
        assertTrue(MD5Utils.verify(raw, second));
        assertFalse(MD5Utils.verify("wrong-password", first));
    }

    @Test
    void encryptWithFixedSaltIsDeterministic() {
        String salt = "0123456789abcdef0123456789abcdef";
        String first = MD5Utils.encrypt("123456", salt);
        String second = MD5Utils.encrypt("123456", salt);

        assertEquals(first, second);
        assertTrue(first.startsWith(salt));
        assertTrue(MD5Utils.verify("123456", first));
    }

    @Test
    void invalidArgumentsHandling() {
        assertThrows(IllegalArgumentException.class, () -> MD5Utils.encrypt(null));
        assertThrows(IllegalArgumentException.class, () -> MD5Utils.encrypt(""));
        assertThrows(IllegalArgumentException.class, () -> MD5Utils.encrypt("123456", "short-salt"));

        assertFalse(MD5Utils.verify(null, "a".repeat(64)));
        assertFalse(MD5Utils.verify("", "a".repeat(64)));
        assertFalse(MD5Utils.verify("123456", null));
        assertFalse(MD5Utils.verify("123456", "123456"));
    }

    @Test
    void encryptAndVerifyWithSalt() {
     String raw = "123456";
     String sqlPassword = MD5Utils.encrypt(raw);
     Boolean result = MD5Utils.verify("123456", sqlPassword);
     assertTrue(result);

    }
}
