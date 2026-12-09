package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.request.UserRegisterRequest;
import com.bit.springblogdemo.pojo.response.CaptchaResponse;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import com.bit.springblogdemo.service.CaptchaService;
import com.bit.springblogdemo.service.UserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户认证与个人信息控制器
 *
 * <p>对外暴露验证码获取、账号注册、验证码登录以及当前用户信息查询四个接口，
 * 所有返回值均由全局 {@link com.bit.springblogdemo.common.advice.ResponseAdvice} 自动封装为统一 {@code Result}。</p>
 */
@RestController
@RequestMapping("/user")
public class UserController {

    /** 图形验证码业务服务 */
    private final CaptchaService captchaService;

    /** 用户认证与信息查询业务服务 */
    private final UserService userService;

    /**
     * 构造方法注入验证码服务与用户服务
     *
     * @param captchaService 图形验证码服务
     * @param userService    用户业务服务
     */
    public UserController(CaptchaService captchaService, UserService userService) {
        this.captchaService = captchaService;
        this.userService = userService;
    }

    /**
     * 获取登录所需的 4 位图形验证码（公开接口）
     *
     * @return 验证码唯一标识及 Base64 图像数据
     */
    @GetMapping("/captcha")
    public CaptchaResponse getCaptcha() {
        return captchaService.generateCaptcha();
    }

    /**
     * 注册新用户账号（公开接口）
     *
     * @param request 经 Bean Validation 校验后的注册请求体
     * @return 注册成功返回 {@code true}
     */
    @PostMapping("/register")
    public Boolean register(@Valid @RequestBody UserRegisterRequest request) {
        return userService.register(request);
    }

    /**
     * 校验图形验证码并登录签发 JWT 令牌（公开接口）
     *
     * @param request 经 Bean Validation 校验后的登录请求体
     * @return JWT 访问令牌及脱敏用户信息
     */
    @PostMapping("/login")
    public UserLoginResponse login(@Valid @RequestBody UserLoginRequest request) {
        return userService.login(request);
    }

    /**
     * 查询当前登录用户的脱敏信息及未删除博客数（受登录拦截器保护）
     *
     * @return 当前用户脱敏信息响应对象
     */
    @GetMapping("/getUserInfo")
    public UserInfoResponse getUserInfo() {
        return userService.getCurrentUserInfo();
    }
}
