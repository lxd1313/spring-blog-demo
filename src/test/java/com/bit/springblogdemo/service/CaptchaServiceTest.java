package com.bit.springblogdemo.service;

import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.pojo.response.CaptchaResponse;
import com.bit.springblogdemo.service.impl.CaptchaServiceImpl;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link CaptchaServiceImpl} 单元测试
 */
class CaptchaServiceTest {

    @Test
    void generateAndVerifyCaseInsensitiveAndOneTime() throws Exception {
        CaptchaServiceImpl service = new CaptchaServiceImpl();
        CaptchaResponse resp = service.generateCaptcha();

        assertNotNull(resp.getCaptchaKey());
        assertFalse(resp.getCaptchaKey().isBlank());
        assertNotNull(resp.getImageBase64());
        assertTrue(resp.getImageBase64().startsWith("data:image/png;base64,"));

        String code = readStoredCode(service, resp.getCaptchaKey());
        assertNotNull(code);

        // 大小写不敏感校验通过
        assertDoesNotThrow(() -> service.verifyAndConsume(resp.getCaptchaKey(), code.toUpperCase(Locale.ROOT)));

        // 一次性消费：同一 key 二次校验应失败
        assertThrows(BlogException.class,
                () -> service.verifyAndConsume(resp.getCaptchaKey(), code));
    }

    @Test
    void rejectWrongEmptyOrUnknownCaptcha() {
        CaptchaServiceImpl service = new CaptchaServiceImpl();
        CaptchaResponse resp = service.generateCaptcha();

        assertThrows(BlogException.class, () -> service.verifyAndConsume("", "abcd"));
        assertThrows(BlogException.class, () -> service.verifyAndConsume(resp.getCaptchaKey(), ""));
        assertThrows(BlogException.class, () -> service.verifyAndConsume("non-existent-key", "abcd"));
        assertThrows(BlogException.class, () -> service.verifyAndConsume(resp.getCaptchaKey(), "WRONG"));
    }

    private String readStoredCode(CaptchaServiceImpl service, String captchaKey) throws Exception {
        Field storeField = CaptchaServiceImpl.class.getDeclaredField("store");
        storeField.setAccessible(true);
        @SuppressWarnings("unchecked")
        Map<String, Object> store = (Map<String, Object>) storeField.get(service);
        Object entry = store.get(captchaKey);
        assertNotNull(entry);
        Method codeMethod = entry.getClass().getDeclaredMethod("code");
        codeMethod.setAccessible(true);
        return (String) codeMethod.invoke(entry);
    }
}
