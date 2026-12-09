package com.bit.springblogdemo.common.utils;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.RegisteredPayload;
import com.bit.springblogdemo.common.config.JwtProperties;
import com.bit.springblogdemo.common.context.LoginUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link JwtUtil} 单元测试：验证签发、解析、验签防篡改及过期校验逻辑
 */
class JwtUtilTest {

    /** 测试用签名密钥 */
    private static final String TEST_SECRET = "unit-test-jwt-secret-key-2026";

    /** 待测 JWT 工具实例 */
    private JwtUtil jwtUtil;

    /**
     * 初始化默认 24 小时有效期的 JwtUtil 实例
     */
    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret(TEST_SECRET);
        properties.setExpireHours(24L);
        jwtUtil = new JwtUtil(properties);
    }

    /**
     * 正常签发的 Token 应包含 iat/exp 声明，并能正确解析出 userId 与 userName
     */
    @Test
    void shouldGenerateAndParseValidToken() {
        String token = jwtUtil.generateToken(101, "zhangsan");

        assertNotNull(token);
        assertEquals(3, token.split("\\.").length);

        // 校验标准时间载荷已正确写入
        JWT rawJwt = JWT.of(token);
        assertNotNull(rawJwt.getPayload(RegisteredPayload.ISSUED_AT));
        assertNotNull(rawJwt.getPayload(RegisteredPayload.EXPIRES_AT));

        LoginUser loginUser = jwtUtil.parseToken(token);
        assertNotNull(loginUser);
        assertEquals(101, loginUser.getUserId());
        assertEquals("zhangsan", loginUser.getUserName());
    }

    /**
     * 篡改 Token 载荷或签名后应被 verify() 拒绝并返回 null
     */
    @Test
    void shouldRejectTamperedToken() {
        String token = jwtUtil.generateToken(1, "zhangsan");
        String[] parts = token.split("\\.");

        // 篡改 Payload（将用户 ID 替换为 2）但保留原签名
        String forgedPayloadJson = "{\"userId\":2,\"userName\":\"admin\",\"iat\":1700000000,\"exp\":4102444800}";
        String forgedPayload = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(forgedPayloadJson.getBytes(StandardCharsets.UTF_8));
        String tamperedPayloadToken = parts[0] + "." + forgedPayload + "." + parts[2];
        assertNull(jwtUtil.parseToken(tamperedPayloadToken));

        // 篡改签名末尾字符
        String signature = parts[2];
        char lastChar = signature.charAt(signature.length() - 1);
        char alteredChar = lastChar == 'A' ? 'B' : 'A';
        String tamperedSigToken = parts[0] + "." + parts[1] + "."
                + signature.substring(0, signature.length() - 1) + alteredChar;
        assertNull(jwtUtil.parseToken(tamperedSigToken));
    }

    /**
     * 使用不同密钥签发的 Token 必须验签失败
     */
    @Test
    void shouldRejectTokenSignedWithDifferentSecret() {
        JwtProperties otherProperties = new JwtProperties();
        otherProperties.setSecret("another-different-secret-key");
        otherProperties.setExpireHours(24L);
        JwtUtil otherJwtUtil = new JwtUtil(otherProperties);

        String tokenFromOtherKey = otherJwtUtil.generateToken(1, "zhangsan");
        assertNull(jwtUtil.parseToken(tokenFromOtherKey));
    }

    /**
     * 已过期的 Token 必须被 validate(0) 拒绝并返回 null
     */
    @Test
    void shouldRejectExpiredToken() {
        long now = System.currentTimeMillis();
        Date issuedAt = new Date(now - 60_000L);
        Date expiresAt = new Date(now - 2_000L);

        String expiredToken = jwtUtil.generateToken(1, "zhangsan", issuedAt, expiresAt);
        assertNull(jwtUtil.parseToken(expiredToken));
    }

    /**
     * 拒绝 alg=none 的无签名伪造令牌，防范算法降级攻击
     */
    @Test
    void shouldRejectNoneAlgorithmToken() {
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        String payload = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"userId\":1,\"userName\":\"admin\",\"exp\":4102444800}".getBytes(StandardCharsets.UTF_8));
        String unsignedToken = header + "." + payload + ".";

        assertNull(jwtUtil.parseToken(unsignedToken));
    }

    /**
     * 空值、空串或格式损坏的字符串应安全返回 null，不向外抛异常
     */
    @Test
    void shouldReturnNullForBlankOrMalformedTokens() {
        assertNull(jwtUtil.parseToken(null));
        assertNull(jwtUtil.parseToken(""));
        assertNull(jwtUtil.parseToken("   "));
        assertNull(jwtUtil.parseToken("not-a-jwt-token"));
        assertNull(jwtUtil.parseToken("a.b.c"));
    }

    /**
     * 签发令牌时传入非法空参数应快速抛出异常
     */
    @Test
    void shouldThrowWhenGenerateWithInvalidArguments() {
        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> jwtUtil.generateToken(null, "zhangsan"));
        assertTrue(ex.getMessage().contains("userId"));
    }
}
