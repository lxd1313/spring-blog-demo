package com.bit.springblogdemo.service;

import cn.hutool.cache.impl.TimedCache;
import com.bit.springblogdemo.pojo.response.CaptchaResponse;
import com.bit.springblogdemo.service.impl.CaptchaServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CaptchaServiceImpl} 单元测试：验证验证码生成、忽略大小写、一次性防重放及超时失效
 */
class CaptchaServiceTest {

    /** 待测验证码服务实例 */
    private CaptchaServiceImpl captchaService;

    /**
     * 初始化默认有效期（120 秒）的验证码服务
     */
    @BeforeEach
    void setUp() {
        captchaService = new CaptchaServiceImpl(120L, 60L);
    }

    /**
     * 释放后台定时清理线程
     */
    @AfterEach
    void tearDown() {
        if (captchaService != null) {
            captchaService.destroy();
        }
    }

    /**
     * 生成的验证码应包含非空 Key、PNG Data URI Base64 图像及 4 位验证码文本
     */
    @Test
    void shouldGenerateFourCharPngBase64Captcha() {
        CaptchaResponse response = captchaService.generateCaptcha();

        assertNotNull(response);
        assertNotNull(response.getCaptchaKey());
        assertFalse(response.getCaptchaKey().isBlank());
        assertNotNull(response.getImageBase64());
        assertTrue(response.getImageBase64().startsWith("data:image/png;base64,"));
        assertTrue(response.getImageBase64().length() > "data:image/png;base64,".length());

        String storedCode = peekCachedCode(captchaService, response.getCaptchaKey());
        assertNotNull(storedCode);
        assertEquals(4, storedCode.length());
    }

    /**
     * 正确验证码应支持首尾去空格与忽略大小写，并在首次校验后立即失效（一次性消费）
     */
    @Test
    void shouldVerifyIgnoringCaseAndTrimThenConsumeOnce() {
        CaptchaResponse response = captchaService.generateCaptcha();
        String key = response.getCaptchaKey();
        String realCode = peekCachedCode(captchaService, key);
        assertNotNull(realCode);

        // 构造带前后空格且反转大小写的输入
        String variantCode = "  " + toggleCase(realCode) + "  ";
        assertTrue(captchaService.verifyAndConsume(key, variantCode));

        // 同一 Key 与正确验证码二次重放必须失败
        assertFalse(captchaService.verifyAndConsume(key, realCode));
    }

    /**
     * 输入错误验证码校验失败后，该 Key 必须已被立即移除，后续传入正确码也不能重放成功
     */
    @Test
    void shouldConsumeAndInvalidateEvenWhenVerificationFails() {
        CaptchaResponse response = captchaService.generateCaptcha();
        String key = response.getCaptchaKey();
        String realCode = peekCachedCode(captchaService, key);
        assertNotNull(realCode);

        // 首次故意提交错误验证码
        assertFalse(captchaService.verifyAndConsume(key, "WRONG"));

        // 二次使用正确验证码重放同一 Key，必须仍然失败
        assertFalse(captchaService.verifyAndConsume(key, realCode));
    }

    /**
     * 缺失、空值或不存在的 Key/Code 均应返回 false
     */
    @Test
    void shouldReturnFalseForNullOrUnknownInputs() {
        assertFalse(captchaService.verifyAndConsume(null, "1234"));
        assertFalse(captchaService.verifyAndConsume("  ", "1234"));
        assertFalse(captchaService.verifyAndConsume("non-existent-key", "1234"));

        CaptchaResponse response = captchaService.generateCaptcha();
        assertFalse(captchaService.verifyAndConsume(response.getCaptchaKey(), null));
    }

    /**
     * 超过有效期的验证码必须自动失效
     */
    @Test
    void shouldFailWhenCaptchaExpired() throws InterruptedException {
        CaptchaServiceImpl shortLivedService = new CaptchaServiceImpl(1L, 60L);
        try {
            CaptchaResponse response = shortLivedService.generateCaptcha();
            String key = response.getCaptchaKey();
            String realCode = peekCachedCode(shortLivedService, key);
            assertNotNull(realCode);

            // 等待略超过 1 秒的有效期
            Thread.sleep(1150L);

            assertFalse(shortLivedService.verifyAndConsume(key, realCode));
        } finally {
            shortLivedService.destroy();
        }
    }

    /**
     * 测试辅助方法：只读窥探缓存中的原始验证码文本（不续期、不破坏封装）
     */
    @SuppressWarnings("unchecked")
    private String peekCachedCode(CaptchaServiceImpl service, String key) {
        TimedCache<String, String> cache =
                (TimedCache<String, String>) ReflectionTestUtils.getField(service, "captchaCache");
        assertNotNull(cache);
        return cache.get(key, false);
    }

    /**
     * 测试辅助方法：反转字符串中英文字母的大小写，用于验证大小写不敏感校验
     */
    private String toggleCase(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        for (char ch : text.toCharArray()) {
            if (Character.isUpperCase(ch)) {
                sb.append(Character.toLowerCase(ch));
            } else if (Character.isLowerCase(ch)) {
                sb.append(Character.toUpperCase(ch));
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }
}
