package com.bit.springblogdemo.common.utils;

import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * MD5 加盐加密与校验工具类
 *
 * <p>加密格式：{@code 32位随机盐值 + 32位MD5十六进制摘要}，共 64 位字符串。</p>
 */
public final class MD5Utils {

    /**
     * 随机盐值长度（去掉连字符后的 UUID 长度）
     */
    private static final int SALT_LENGTH = 32;

    /**
     * 最终密文总长度（32 位盐值 + 32 位 MD5 摘要）
     */
    private static final int CIPHERTEXT_LENGTH = 64;

    private MD5Utils() {
    }

    /**
     * 使用随机 UUID 盐值对明文密码进行 MD5 加密
     *
     * @param password 明文密码，不能为空
     * @return 64 位字符串（前 32 位为盐值，后 32 位为 MD5 摘要）
     */
    public static String encrypt(String password) {
        String salt = UUID.randomUUID().toString().replace("-", "");
        return encrypt(password, salt);
    }

    /**
     * 使用指定 32 位盐值对明文密码进行 MD5 加密
     *
     * @param password 明文密码，不能为空
     * @param salt     32 位盐值
     * @return 64 位字符串（前 32 位为盐值，后 32 位为 MD5 摘要）
     */
    public static String encrypt(String password, String salt) {
        if (!StringUtils.hasLength(password)) {
            throw new IllegalArgumentException("明文密码不能为空");
        }
        if (!StringUtils.hasLength(salt) || salt.length() != SALT_LENGTH) {
            throw new IllegalArgumentException("盐值长度必须为 " + SALT_LENGTH + " 位");
        }
        String md5Hex = DigestUtils.md5DigestAsHex((salt + password).getBytes(StandardCharsets.UTF_8));
        return salt + md5Hex;
    }

    /**
     * 校验明文密码与数据库存储的密文是否匹配
     *
     * @param inputPassword 用户输入的明文密码
     * @param sqlPassword   数据库存储的 64 位密文（盐值 + MD5 摘要）
     * @return true 表示密码一致
     */
    public static boolean verify(String inputPassword, String sqlPassword) {
        if (!StringUtils.hasLength(inputPassword)
                || !StringUtils.hasLength(sqlPassword)
                || sqlPassword.length() != CIPHERTEXT_LENGTH) {
            return false;
        }
        String salt = sqlPassword.substring(0, SALT_LENGTH);
        String expected = encrypt(inputPassword, salt);
        return expected.equals(sqlPassword);
    }
}
