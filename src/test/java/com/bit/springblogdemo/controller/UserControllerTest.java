package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.common.advice.ExceptionAdvice;
import com.bit.springblogdemo.common.advice.ResponseAdvice;
import com.bit.springblogdemo.common.config.JwtProperties;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.interceptor.LoginInterceptor;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.pojo.response.CaptchaResponse;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import com.bit.springblogdemo.service.CaptchaService;
import com.bit.springblogdemo.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link UserController} 独立 MockMvc 单元测试
 *
 * <p>验证 4 个用户接口的路由、入参 Bean Validation、全局统一响应包装、敏感字段脱敏以及拦截器 401 保护。</p>
 */
@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private CaptchaService captchaService;

    @Mock
    private UserService userService;

    /** 不挂拦截器的控制器 MockMvc（测试公开接口与参数校验） */
    private MockMvc mockMvc;

    /** 挂载 LoginInterceptor 的 MockMvc（测试鉴权拦截链路） */
    private MockMvc securedMockMvc;

    /** 测试用 JWT 工具，用于生成合法 Bearer Token */
    private JwtUtil jwtUtil;

    /**
     * 初始化控制器、全局切面与拦截器测试环境
     */
    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper();
        ResponseAdvice responseAdvice = new ResponseAdvice();
        ReflectionTestUtils.setField(responseAdvice, "objectMapper", objectMapper);

        UserController controller = new UserController(captchaService, userService);
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new ExceptionAdvice(), responseAdvice)
                .build();

        JwtProperties jwtProperties = new JwtProperties();
        jwtProperties.setSecret("controller-test-jwt-secret-key-2026");
        jwtProperties.setExpireHours(24L);
        jwtUtil = new JwtUtil(jwtProperties);
        LoginInterceptor loginInterceptor = new LoginInterceptor(jwtUtil, objectMapper);

        securedMockMvc = MockMvcBuilders.standaloneSetup(controller)
                .addInterceptors(loginInterceptor)
                .setControllerAdvice(new ExceptionAdvice(), responseAdvice)
                .build();
    }

    /**
     * 清理测试线程上下文
     */
    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    /**
     * GET /user/captcha 应返回统一包装的 captchaKey 与 Base64 图像数据
     */
    @Test
    void shouldReturnCaptchaPayload() throws Exception {
        when(captchaService.generateCaptcha())
                .thenReturn(new CaptchaResponse("key-123", "data:image/png;base64,iVBORw0KGgo="));

        mockMvc.perform(get("/user/captcha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.SUCCESS.getCode()))
                .andExpect(jsonPath("$.data.captchaKey").value("key-123"))
                .andExpect(jsonPath("$.data.imageBase64").value("data:image/png;base64,iVBORw0KGgo="));
    }

    /**
     * POST /user/register 合法参数应成功注册并返回 data=true
     */
    @Test
    void shouldRegisterUserWhenRequestValid() throws Exception {
        when(userService.register(any())).thenReturn(true);

        String body = """
                {
                  "userName": "newbie",
                  "password": "password123",
                  "confirmPassword": "password123",
                  "githubUrl": "https://github.com/newbie"
                }
                """;

        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.SUCCESS.getCode()))
                .andExpect(jsonPath("$.data").value(true));
    }

    /**
     * POST /user/register 用户名过短或 githubUrl 含非法协议时应被 @Valid 拦截返回 400
     */
    @Test
    void shouldReturn400WhenRegisterParamsInvalid() throws Exception {
        String invalidUserNameBody = """
                {
                  "userName": "a",
                  "password": "password123",
                  "confirmPassword": "password123"
                }
                """;

        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidUserNameBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.BAD_REQUEST.getCode()));

        String xssGithubBody = """
                {
                  "userName": "normaluser",
                  "password": "password123",
                  "confirmPassword": "password123",
                  "githubUrl": "javascript:alert(1)"
                }
                """;

        mockMvc.perform(post("/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(xssGithubBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.BAD_REQUEST.getCode()));

        verify(userService, never()).register(any());
    }

    /**
     * POST /user/login 应返回 token 与严格脱敏的 userInfo，响应体中严禁出现 password 和 deleteFlag
     */
    @Test
    void shouldLoginAndNeverExposeSensitiveFields() throws Exception {
        UserInfoResponse userInfo = new UserInfoResponse(
                1,
                "zhangsan",
                "https://github.com/zhangsan",
                4L,
                LocalDateTime.of(2026, 3, 15, 8, 30, 45)
        );
        when(userService.login(any())).thenReturn(new UserLoginResponse("jwt-token-abc", userInfo));

        String body = """
                {
                  "userName": "zhangsan",
                  "password": "123456",
                  "captchaKey": "key-1",
                  "captchaCode": "xy12"
                }
                """;

        MvcResult result = mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.SUCCESS.getCode()))
                .andExpect(jsonPath("$.data.token").value("jwt-token-abc"))
                .andExpect(jsonPath("$.data.userInfo.id").value(1))
                .andExpect(jsonPath("$.data.userInfo.userName").value("zhangsan"))
                .andExpect(jsonPath("$.data.userInfo.blogCount").value(4))
                .andExpect(jsonPath("$.data.userInfo.createTime").value("2026-03-15 08:30:45"))
                .andExpect(jsonPath("$.data.userInfo.password").doesNotExist())
                .andExpect(jsonPath("$.data.userInfo.deleteFlag").doesNotExist())
                .andReturn();

        String rawJson = result.getResponse().getContentAsString();
        assertFalse(rawJson.contains("\"password\""));
        assertFalse(rawJson.contains("\"deleteFlag\""));
    }

    /**
     * POST /user/login 缺少验证码参数时应返回 HTTP 400
     */
    @Test
    void shouldReturn400WhenLoginMissingCaptcha() throws Exception {
        String body = """
                {
                  "userName": "zhangsan",
                  "password": "123456",
                  "captchaKey": "",
                  "captchaCode": ""
                }
                """;

        mockMvc.perform(post("/user/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.BAD_REQUEST.getCode()));

        verify(userService, never()).login(any());
    }

    /**
     * GET /user/getUserInfo 未携带有效 Token 时必须被 LoginInterceptor 拦截并返回 HTTP 401；
     * 携带有效 Bearer Token 时返回脱敏用户信息
     */
    @Test
    void shouldProtectGetUserInfoWithLoginInterceptor() throws Exception {
        // 1. 未携带 Authorization 请求头 -> 401
        securedMockMvc.perform(get("/user/getUserInfo"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.UNAUTHORIZED.getCode()))
                .andExpect(jsonPath("$.msg").value("未登录或登录已过期"));

        // 2. 携带有效 Bearer Token -> 200 并返回脱敏信息
        UserInfoResponse userInfo = new UserInfoResponse(
                1,
                "zhangsan",
                "https://github.com/zhangsan",
                2L,
                LocalDateTime.of(2026, 4, 1, 10, 0, 0)
        );
        when(userService.getCurrentUserInfo()).thenReturn(userInfo);
        String token = jwtUtil.generateToken(1, "zhangsan");

        MvcResult result = securedMockMvc.perform(get("/user/getUserInfo")
                        .header(Constant.AUTHORIZATION_HEADER, Constant.BEARER_PREFIX + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ResultCodeEnum.SUCCESS.getCode()))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.userName").value("zhangsan"))
                .andExpect(jsonPath("$.data.blogCount").value(2))
                .andExpect(jsonPath("$.data.createTime").value("2026-04-01 10:00:00"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.deleteFlag").doesNotExist())
                .andReturn();

        String rawJson = result.getResponse().getContentAsString();
        assertFalse(rawJson.contains("\"password\""));
        assertFalse(rawJson.contains("\"deleteFlag\""));
    }
}
