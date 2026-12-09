package com.bit.springblogdemo.common.interceptor;

import com.bit.springblogdemo.common.config.JwtProperties;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.utils.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link LoginInterceptor} 单元测试：验证 Bearer Token 解析、401 JSON 拦截及 ThreadLocal 清理
 */
class LoginInterceptorTest {

    /** 待测登录拦截器 */
    private LoginInterceptor loginInterceptor;

    /** 真实 JWT 工具实例 */
    private JwtUtil jwtUtil;

    /** Jackson 3 ObjectMapper */
    private ObjectMapper objectMapper;

    /**
     * 初始化测试依赖并清理上下文
     */
    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("interceptor-test-secret-key-2026");
        properties.setExpireHours(24L);
        jwtUtil = new JwtUtil(properties);
        objectMapper = new ObjectMapper();
        loginInterceptor = new LoginInterceptor(jwtUtil, objectMapper);
        UserContext.clear();
    }

    /**
     * 每个用例结束后兜底清理 ThreadLocal，避免测试间状态污染
     */
    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    /**
     * 缺少 Authorization 请求头时应拦截并返回 HTTP 401 及统一 UTF-8 JSON 响应
     */
    @Test
    void shouldRejectWhenAuthorizationHeaderMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/blog/getList");
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = loginInterceptor.preHandle(request, response, new Object());

        assertFalse(allowed);
        assertEquals(401, response.getStatus());
        assertNotNull(response.getContentType());
        assertTrue(response.getContentType().contains("application/json"));
        assertEquals("UTF-8", response.getCharacterEncoding());

        JsonNode body = objectMapper.readTree(response.getContentAsString());
        assertEquals(ResultCodeEnum.UNAUTHORIZED.getCode(), body.path("code").asInt());
        assertEquals("未登录或登录已过期", body.path("msg").asString());
        assertNull(UserContext.get());
    }

    /**
     * 请求头未携带标准 Bearer 前缀或令牌为空时应返回 HTTP 401
     */
    @Test
    void shouldRejectWhenBearerPrefixInvalidOrTokenBlank() throws Exception {
        MockHttpServletRequest wrongPrefixReq = new MockHttpServletRequest("GET", "/user/getUserInfo");
        wrongPrefixReq.addHeader(Constant.AUTHORIZATION_HEADER, "Basic dGVzdDoxMjM=");
        MockHttpServletResponse wrongPrefixResp = new MockHttpServletResponse();

        assertFalse(loginInterceptor.preHandle(wrongPrefixReq, wrongPrefixResp, new Object()));
        assertEquals(401, wrongPrefixResp.getStatus());

        MockHttpServletRequest emptyTokenReq = new MockHttpServletRequest("GET", "/user/getUserInfo");
        emptyTokenReq.addHeader(Constant.AUTHORIZATION_HEADER, Constant.BEARER_PREFIX + "   ");
        MockHttpServletResponse emptyTokenResp = new MockHttpServletResponse();

        assertFalse(loginInterceptor.preHandle(emptyTokenReq, emptyTokenResp, new Object()));
        assertEquals(401, emptyTokenResp.getStatus());
    }

    /**
     * 携带篡改或已过期的 Bearer Token 时应返回 HTTP 401
     */
    @Test
    void shouldRejectExpiredOrTamperedToken() throws Exception {
        long now = System.currentTimeMillis();
        String expiredToken = jwtUtil.generateToken(1, "zhangsan", new Date(now - 20_000L), new Date(now - 2_000L));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/user/getUserInfo");
        request.addHeader(Constant.AUTHORIZATION_HEADER, Constant.BEARER_PREFIX + expiredToken);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = loginInterceptor.preHandle(request, response, new Object());

        assertFalse(allowed);
        assertEquals(401, response.getStatus());
        assertNull(UserContext.get());
    }

    /**
     * 携带有效 Bearer Token 时应放行并写入 UserContext；afterCompletion 必须清空 ThreadLocal
     */
    @Test
    void shouldPopulateUserContextAndClearOnAfterCompletion() throws Exception {
        String validToken = jwtUtil.generateToken(7, "lisi");
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/user/getUserInfo");
        request.addHeader(Constant.AUTHORIZATION_HEADER, Constant.BEARER_PREFIX + validToken);
        MockHttpServletResponse response = new MockHttpServletResponse();

        boolean allowed = loginInterceptor.preHandle(request, response, new Object());

        assertTrue(allowed);
        assertEquals(7, UserContext.getUserId());
        assertEquals("lisi", UserContext.getUserName());

        // 即使业务执行抛出异常，afterCompletion 也必须可靠清理上下文防内存泄漏
        loginInterceptor.afterCompletion(request, response, new Object(), new RuntimeException("模拟业务异常"));
        assertNull(UserContext.get());
        assertNull(UserContext.getUserId());
        assertNull(UserContext.getUserName());
    }
}
