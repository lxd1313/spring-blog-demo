package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.request.UserRegisterRequest;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;

/**
 * 用户注册、登录与当前用户信息查询服务接口
 */
public interface UserService {

    /**
     * 注册新用户账号
     *
     * @param request 注册请求参数（用户名、密码、确认密码、可选 GitHub 链接）
     * @return 注册成功返回 {@code true}
     */
    Boolean register(UserRegisterRequest request);

    /**
     * 校验图形验证码与账号密码并签发 JWT 登录令牌
     *
     * @param request 登录请求参数（用户名、密码、验证码标识、验证码文本）
     * @return 包含 JWT 令牌与脱敏用户信息的登录响应对象
     */
    UserLoginResponse login(UserLoginRequest request);

    /**
     * 根据当前线程 {@link com.bit.springblogdemo.common.context.UserContext} 获取已登录用户详情及博客统计数
     *
     * @return 脱敏后的当前用户信息响应对象
     */
    UserInfoResponse getCurrentUserInfo();

    /**
     * 按用户主键查询脱敏后的用户信息及未删除博客总数
     *
     * @param userId 用户主键 ID
     * @return 脱敏后的用户信息响应对象
     */
    UserInfoResponse getUserInfoById(Integer userId);
}
