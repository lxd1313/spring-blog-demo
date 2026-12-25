package com.bit.springblogdemo.controller;

import com.bit.springblogdemo.pojo.request.ChangePasswordRequest;
import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.request.UserProfileUpdateRequest;
import com.bit.springblogdemo.pojo.request.UserRegisterRequest;
import com.bit.springblogdemo.pojo.response.CaptchaResponse;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import com.bit.springblogdemo.service.CaptchaService;
import com.bit.springblogdemo.service.UserService;
import jakarta.validation.constraints.NotNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/user")
public class UserController {

    @Autowired
    private UserService userService;
    @Autowired
    private CaptchaService captchaService;

    @GetMapping("/captcha")
    public CaptchaResponse getCaptcha() {
        return captchaService.generateCaptcha();
    }

    @PostMapping("/login")
    public UserLoginResponse login(@Validated @RequestBody UserLoginRequest userLoginRequest) {
        log.info("用户登录: {}", userLoginRequest.getUserName());
        return userService.login(userLoginRequest);
    }

    @PostMapping("/register")
    public UserLoginResponse register(@Validated @RequestBody UserRegisterRequest registerRequest) {
        log.info("用户注册: {}", registerRequest.getUserName());
        return userService.register(registerRequest);
    }

    @GetMapping("/getUserInfo")
    public UserInfoResponse getUserInfo(@NotNull Integer userId) {
        log.info("获取用户信息: {}", userId);
        return userService.getUserInfo(userId);
    }

    @GetMapping("/getAuthorInfo")
    public UserInfoResponse getAuthorInfo(@NotNull Integer blogId) {
        log.info("获取作者信息: {}", blogId);
        return userService.getAuthorInfo(blogId);
    }

    @GetMapping("/getCurrentUser")
    public UserInfoResponse getCurrentUser() {
        return userService.getCurrentUser();
    }

    @PostMapping("/updateProfile")
    public UserInfoResponse updateProfile(@Validated @RequestBody UserProfileUpdateRequest request) {
        return userService.updateProfile(request);
    }

    @PostMapping("/changePassword")
    public Boolean changePassword(@Validated @RequestBody ChangePasswordRequest request) {
        return userService.changePassword(request);
    }
}