package com.bit.springblogdemo.jwt;

import com.bit.springblogdemo.common.utils.JwtUtil;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JWT 令牌生成与验签单元测试
 * 使用符合 RFC 7518 HS256 >= 256-bit 规范的 JwtUtil，替换历史 6 字节弱密钥演示代码。
 */
public class JwtTest {

    @Test
    public void testGenerateAndVerifyToken() {
        String token = JwtUtil.generateToken(1, "zhangsan");
        assertNotNull(token);
        assertTrue(token.split("\\.").length == 3, "JWT 应包含三段结构");
        assertTrue(JwtUtil.verify(token), "合法令牌应通过验签");
        assertEquals(1, JwtUtil.getUserId(token), "解析出的 userId 应与签发一致");
        assertFalse(JwtUtil.verify(token + "tampered"), "篡改后的令牌必须验签失败");
    }
}
