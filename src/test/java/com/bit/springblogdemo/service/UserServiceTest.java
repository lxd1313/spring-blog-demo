package com.bit.springblogdemo.service;

import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.LoginUser;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.request.UserRegisterRequest;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import com.bit.springblogdemo.service.impl.UserServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link UserServiceImpl} 单元测试（基于 Mockito，不依赖外部 MySQL）
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private BlogMapper blogMapper;

    @Mock
    private CaptchaService captchaService;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private UserServiceImpl userService;

    /**
     * 清理测试线程中的登录用户上下文
     */
    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    /**
     * 注册参数合法且用户名未占用时应规范化字段、保存用户并返回 true
     */
    @Test
    void shouldRegisterNewUserSuccessfully() {
        UserRegisterRequest request = new UserRegisterRequest();
        request.setUserName("  wangwu  ");
        request.setPassword("123456");
        request.setConfirmPassword("123456");
        request.setGithubUrl("  https://github.com/wangwu  ");

        when(userMapper.selectOne(any())).thenReturn(null);
        when(userMapper.insert(any(UserInfo.class))).thenReturn(1);

        Boolean result = userService.register(request);

        assertTrue(result);
        ArgumentCaptor<UserInfo> captor = ArgumentCaptor.forClass(UserInfo.class);
        verify(userMapper).insert(captor.capture());
        UserInfo saved = captor.getValue();
        assertEquals("wangwu", saved.getUserName());
        assertEquals("123456", saved.getPassword());
        assertEquals("https://github.com/wangwu", saved.getGithubUrl());
        assertEquals(Constant.UNDELETED, saved.getDeleteFlag());
    }

    /**
     * 可选 githubUrl 为空串时应正常注册并存为 null
     */
    @Test
    void shouldRegisterSuccessfullyWithEmptyGithubUrl() {
        UserRegisterRequest request = new UserRegisterRequest();
        request.setUserName("zhaoliu");
        request.setPassword("pass1234");
        request.setConfirmPassword("pass1234");
        request.setGithubUrl("   ");

        when(userMapper.selectOne(any())).thenReturn(null);
        when(userMapper.insert(any(UserInfo.class))).thenReturn(1);

        assertTrue(userService.register(request));
        ArgumentCaptor<UserInfo> captor = ArgumentCaptor.forClass(UserInfo.class);
        verify(userMapper).insert(captor.capture());
        assertNull(captor.getValue().getGithubUrl());
    }

    /**
     * 两次密码不一致时应拒绝注册并抛出 400 业务异常
     */
    @Test
    void shouldRejectRegisterWhenPasswordsMismatch() {
        UserRegisterRequest request = new UserRegisterRequest();
        request.setUserName("wangwu");
        request.setPassword("123456");
        request.setConfirmPassword("654321");

        BlogException ex = assertThrows(BlogException.class, () -> userService.register(request));

        assertEquals(ResultCodeEnum.BAD_REQUEST.getCode(), ex.getCode());
        assertEquals("两次输入的密码不一致", ex.getMessage());
        verify(userMapper, never()).insert(any(UserInfo.class));
    }

    /**
     * 危险协议（如 javascript:）的 githubUrl 必须被拦截
     */
    @Test
    void shouldRejectRegisterWithDangerousGithubUrl() {
        UserRegisterRequest request = new UserRegisterRequest();
        request.setUserName("wangwu");
        request.setPassword("123456");
        request.setConfirmPassword("123456");
        request.setGithubUrl("javascript:alert(1)");

        BlogException ex = assertThrows(BlogException.class, () -> userService.register(request));

        assertEquals(ResultCodeEnum.BAD_REQUEST.getCode(), ex.getCode());
        verify(userMapper, never()).insert(any(UserInfo.class));
    }

    /**
     * 用户名已存在时应抛出 400 业务异常
     */
    @Test
    void shouldRejectRegisterWhenUsernameAlreadyExists() {
        UserRegisterRequest request = new UserRegisterRequest();
        request.setUserName("zhangsan");
        request.setPassword("123456");
        request.setConfirmPassword("123456");

        UserInfo existing = new UserInfo();
        existing.setId(1);
        existing.setUserName("zhangsan");
        when(userMapper.selectOne(any())).thenReturn(existing);

        BlogException ex = assertThrows(BlogException.class, () -> userService.register(request));

        assertEquals(ResultCodeEnum.BAD_REQUEST.getCode(), ex.getCode());
        assertEquals("用户名已存在", ex.getMessage());
        verify(userMapper, never()).insert(any(UserInfo.class));
    }

    /**
     * 并发插入触发数据库唯一键冲突时应转换为友好 400 提示
     */
    @Test
    void shouldTranslateDuplicateKeyOnConcurrentRegister() {
        UserRegisterRequest request = new UserRegisterRequest();
        request.setUserName("raceuser");
        request.setPassword("123456");
        request.setConfirmPassword("123456");

        when(userMapper.selectOne(any())).thenReturn(null);
        when(userMapper.insert(any(UserInfo.class))).thenThrow(new DuplicateKeyException("duplicate"));

        BlogException ex = assertThrows(BlogException.class, () -> userService.register(request));

        assertEquals(ResultCodeEnum.BAD_REQUEST.getCode(), ex.getCode());
        assertEquals("用户名已存在", ex.getMessage());
    }

    /**
     * 验证码与账号密码均正确时应返回 JWT 令牌与脱敏后的用户信息（含博客总数）
     */
    @Test
    void shouldLoginSuccessfullyAndReturnTokenWithSanitizedUserInfo() {
        UserLoginRequest request = new UserLoginRequest();
        request.setUserName("zhangsan");
        request.setPassword("123456");
        request.setCaptchaKey("cap-key-1");
        request.setCaptchaCode("ab12");

        LocalDateTime createdAt = LocalDateTime.of(2026, 1, 10, 12, 30, 0);
        UserInfo dbUser = new UserInfo();
        dbUser.setId(1);
        dbUser.setUserName("zhangsan");
        dbUser.setPassword("123456");
        dbUser.setGithubUrl("https://github.com/zhangsan");
        dbUser.setDeleteFlag(Constant.UNDELETED);
        dbUser.setCreateTime(createdAt);

        when(captchaService.verifyAndConsume("cap-key-1", "ab12")).thenReturn(true);
        when(userMapper.selectOne(any())).thenReturn(dbUser);
        when(blogMapper.selectCount(any())).thenReturn(5L);
        when(jwtUtil.generateToken(1, "zhangsan")).thenReturn("mock.jwt.token");

        UserLoginResponse response = userService.login(request);

        assertNotNull(response);
        assertEquals("mock.jwt.token", response.getToken());
        assertNotNull(response.getUserInfo());
        assertEquals(1, response.getUserInfo().getId());
        assertEquals("zhangsan", response.getUserInfo().getUserName());
        assertEquals("https://github.com/zhangsan", response.getUserInfo().getGithubUrl());
        assertEquals(5L, response.getUserInfo().getBlogCount());
        assertEquals(createdAt, response.getUserInfo().getCreateTime());
    }

    /**
     * 验证码错误或过期时应直接拒绝登录，且不得查询用户表或签发令牌
     */
    @Test
    void shouldRejectLoginWhenCaptchaInvalid() {
        UserLoginRequest request = new UserLoginRequest();
        request.setUserName("zhangsan");
        request.setPassword("123456");
        request.setCaptchaKey("cap-key-2");
        request.setCaptchaCode("0000");

        when(captchaService.verifyAndConsume("cap-key-2", "0000")).thenReturn(false);

        BlogException ex = assertThrows(BlogException.class, () -> userService.login(request));

        assertEquals(ResultCodeEnum.BAD_REQUEST.getCode(), ex.getCode());
        assertEquals("验证码错误或已过期", ex.getMessage());
        verify(userMapper, never()).selectOne(any());
        verify(jwtUtil, never()).generateToken(any(), any());
    }

    /**
     * 密码错误时应抛出统一错误提示且不签发 JWT
     */
    @Test
    void shouldRejectLoginWhenPasswordWrong() {
        UserLoginRequest request = new UserLoginRequest();
        request.setUserName("zhangsan");
        request.setPassword("wrong-pwd");
        request.setCaptchaKey("cap-key-3");
        request.setCaptchaCode("abcd");

        UserInfo dbUser = new UserInfo();
        dbUser.setId(1);
        dbUser.setUserName("zhangsan");
        dbUser.setPassword("123456");
        dbUser.setDeleteFlag(Constant.UNDELETED);

        when(captchaService.verifyAndConsume("cap-key-3", "abcd")).thenReturn(true);
        when(userMapper.selectOne(any())).thenReturn(dbUser);

        BlogException ex = assertThrows(BlogException.class, () -> userService.login(request));

        assertEquals(ResultCodeEnum.BAD_REQUEST.getCode(), ex.getCode());
        assertEquals("用户名或密码错误", ex.getMessage());
        verify(jwtUtil, never()).generateToken(any(), any());
    }

    /**
     * 已登录用户获取自身信息时应根据 UserContext 查询并统计未删除博客数
     */
    @Test
    void shouldGetCurrentUserInfoFromUserContext() {
        UserContext.set(new LoginUser(2, "lisi"));

        UserInfo dbUser = new UserInfo();
        dbUser.setId(2);
        dbUser.setUserName("lisi");
        dbUser.setPassword("123456");
        dbUser.setGithubUrl("https://gitee.com/lisi");
        dbUser.setDeleteFlag(Constant.UNDELETED);
        dbUser.setCreateTime(LocalDateTime.of(2026, 2, 1, 9, 0, 0));

        when(userMapper.selectById(2)).thenReturn(dbUser);
        when(blogMapper.selectCount(any())).thenReturn(3L);

        UserInfoResponse info = userService.getCurrentUserInfo();

        assertEquals(2, info.getId());
        assertEquals("lisi", info.getUserName());
        assertEquals("https://gitee.com/lisi", info.getGithubUrl());
        assertEquals(3L, info.getBlogCount());
    }

    /**
     * UserContext 未写入登录态时获取当前用户信息应抛出 401 业务异常
     */
    @Test
    void shouldThrowUnauthorizedWhenUserContextEmpty() {
        UserContext.clear();

        BlogException ex = assertThrows(BlogException.class, () -> userService.getCurrentUserInfo());

        assertEquals(ResultCodeEnum.UNAUTHORIZED.getCode(), ex.getCode());
    }

    /**
     * 当前上下文用户已被逻辑删除或不存在时应抛出 404 业务异常
     */
    @Test
    void shouldThrowNotFoundWhenCurrentUserMissingOrDeleted() {
        UserContext.set(new LoginUser(99, "ghost"));
        when(userMapper.selectById(99)).thenReturn(null);

        BlogException ex = assertThrows(BlogException.class, () -> userService.getCurrentUserInfo());
        assertEquals(ResultCodeEnum.NOT_FOUND.getCode(), ex.getCode());
    }
}
