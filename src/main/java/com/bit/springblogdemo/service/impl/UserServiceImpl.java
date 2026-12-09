package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.request.UserRegisterRequest;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import com.bit.springblogdemo.service.CaptchaService;
import com.bit.springblogdemo.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 用户核心业务服务实现类
 *
 * <p>负责账号注册、验证码登录签发 JWT 以及当前登录用户信息（含未删除博客计数）的组装；
 * 为兼容初始演示 SQL 中的账号密码，密码按明文保存与校验，但所有对外响应对象均严格脱敏。</p>
 */
@Slf4j
@Service
public class UserServiceImpl implements UserService {

    /** 用户名最小允许长度 */
    private static final int MIN_USERNAME_LENGTH = 2;

    /** 用户名最大允许长度 */
    private static final int MAX_USERNAME_LENGTH = 32;

    /** 密码最小允许长度 */
    private static final int MIN_PASSWORD_LENGTH = 4;

    /** 密码最大允许长度 */
    private static final int MAX_PASSWORD_LENGTH = 64;

    /** GitHub 链接最大允许长度（与数据库字段 VARCHAR(128) 对齐） */
    private static final int MAX_GITHUB_URL_LENGTH = 128;

    /** 允许的 HTTP 协议前缀 */
    private static final String HTTP_PREFIX = "http://";

    /** 允许的 HTTPS 协议前缀 */
    private static final String HTTPS_PREFIX = "https://";

    /** 用户表数据访问层 */
    private final UserMapper userMapper;

    /** 博客表数据访问层（用于统计用户未删除博客总数） */
    private final BlogMapper blogMapper;

    /** 图形验证码服务 */
    private final CaptchaService captchaService;

    /** JWT 签发工具 */
    private final JwtUtil jwtUtil;

    /**
     * 构造方法注入全部依赖组件
     *
     * @param userMapper     用户 Mapper
     * @param blogMapper     博客 Mapper
     * @param captchaService 图形验证码服务
     * @param jwtUtil        JWT 签发工具
     */
    public UserServiceImpl(UserMapper userMapper,
                           BlogMapper blogMapper,
                           CaptchaService captchaService,
                           JwtUtil jwtUtil) {
        this.userMapper = userMapper;
        this.blogMapper = blogMapper;
        this.captchaService = captchaService;
        this.jwtUtil = jwtUtil;
    }

    /**
     * 注册新用户：执行参数二次校验、密码一致性检查、用户名唯一性检查并写入数据库
     *
     * @param request 注册请求参数
     * @return 插入成功返回 {@code true}
     */
    @Override
    public Boolean register(UserRegisterRequest request) {
        if (request == null) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "注册信息不能为空");
        }
        String userName = request.getUserName() != null ? request.getUserName().trim() : "";
        if (userName.length() < MIN_USERNAME_LENGTH || userName.length() > MAX_USERNAME_LENGTH) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "用户名长度须在 2 到 32 个字符之间");
        }
        String password = request.getPassword();
        if (password == null || password.isBlank()
                || password.length() < MIN_PASSWORD_LENGTH
                || password.length() > MAX_PASSWORD_LENGTH) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "密码长度须在 4 到 64 个字符之间");
        }
        if (!password.equals(request.getConfirmPassword())) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "两次输入的密码不一致");
        }
        String normalizedGithubUrl = normalizeAndValidateGithubUrl(request.getGithubUrl());

        // 先检查用户名是否已存在（使用 QueryWrapper 兼顾清晰度与无容器单测兼容性）
        UserInfo existingUser = userMapper.selectOne(
                new QueryWrapper<UserInfo>().eq("user_name", userName));
        if (existingUser != null) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "用户名已存在");
        }

        // 组装实体写入数据库（明文密码保持兼容 init.sql）
        UserInfo newUser = new UserInfo();
        newUser.setUserName(userName);
        newUser.setPassword(password);
        newUser.setGithubUrl(normalizedGithubUrl);
        newUser.setDeleteFlag(Constant.UNDELETED);

        int insertedRows;
        try {
            insertedRows = userMapper.insert(newUser);
        } catch (DuplicateKeyException e) {
            // 兜底并发注册引发的唯一索引冲突，转为友好业务提示
            log.warn("并发注册触发用户名唯一键冲突: userName={}", userName);
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "用户名已存在");
        }
        log.info("新用户注册成功: userName={}", userName);
        return insertedRows > 0;
    }

    /**
     * 用户登录：先校验并一次性消费图形验证码，再核对用户名与密码，最后签发 JWT 令牌
     *
     * @param request 登录请求参数
     * @return 登录响应对象（含 JWT 令牌与脱敏用户信息）
     */
    @Override
    public UserLoginResponse login(UserLoginRequest request) {
        if (request == null) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "登录信息不能为空");
        }
        // 第一步：优先校验并一次性消费验证码，防范暴力猜解与重放攻击
        boolean captchaPassed = captchaService.verifyAndConsume(
                request.getCaptchaKey(), request.getCaptchaCode());
        if (!captchaPassed) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "验证码错误或已过期");
        }

        // 第二步：查询未逻辑删除的用户记录并核对密码
        String userName = request.getUserName() != null ? request.getUserName().trim() : "";
        UserInfo userInfo = userMapper.selectOne(new QueryWrapper<UserInfo>()
                .eq("user_name", userName)
                .eq("delete_flag", Constant.UNDELETED));
        if (userInfo == null || !Objects.equals(userInfo.getPassword(), request.getPassword())) {
            // 故意不区分“用户不存在”和“密码错误”，防止探测有效账号
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "用户名或密码错误");
        }

        // 第三步：组装脱敏用户信息并签发无状态 JWT 令牌
        UserInfoResponse userInfoResponse = buildUserInfoResponse(userInfo);
        String token = jwtUtil.generateToken(userInfo.getId(), userInfo.getUserName());
        log.info("用户登录成功: userId={}, userName={}", userInfo.getId(), userInfo.getUserName());
        return new UserLoginResponse(token, userInfoResponse);
    }

    /**
     * 获取当前已登录用户的脱敏信息及博客统计数
     *
     * @return 当前用户信息响应对象
     */
    @Override
    public UserInfoResponse getCurrentUserInfo() {
        Integer currentUserId = UserContext.getUserId();
        if (currentUserId == null) {
            throw new BlogException(ResultCodeEnum.UNAUTHORIZED, "未登录或登录已过期");
        }
        return getUserInfoById(currentUserId);
    }

    /**
     * 根据用户 ID 查询用户信息并统计其未删除博客数
     *
     * @param userId 用户主键 ID
     * @return 脱敏后的用户信息响应对象
     */
    @Override
    public UserInfoResponse getUserInfoById(Integer userId) {
        if (userId == null) {
            throw new BlogException(ResultCodeEnum.UNAUTHORIZED, "未登录或登录已过期");
        }
        UserInfo userInfo = userMapper.selectById(userId);
        if (userInfo == null || Integer.valueOf(Constant.DELETED).equals(userInfo.getDeleteFlag())) {
            throw new BlogException(ResultCodeEnum.NOT_FOUND, "用户不存在");
        }
        return buildUserInfoResponse(userInfo);
    }

    /**
     * 规范化并校验可选的 GitHub 主页链接，拒绝非 http(s) 协议（防止 XSS/危险协议注入）
     *
     * @param rawGithubUrl 原始输入的链接字符串
     * @return 规范化后的安全链接，未填写时返回 {@code null}
     */
    private String normalizeAndValidateGithubUrl(String rawGithubUrl) {
        if (rawGithubUrl == null || rawGithubUrl.isBlank()) {
            return null;
        }
        String trimmed = rawGithubUrl.trim();
        if (trimmed.length() > MAX_GITHUB_URL_LENGTH) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "GitHub 链接长度不能超过 128 个字符");
        }
        boolean validHttp = trimmed.startsWith(HTTP_PREFIX) && trimmed.length() > HTTP_PREFIX.length();
        boolean validHttps = trimmed.startsWith(HTTPS_PREFIX) && trimmed.length() > HTTPS_PREFIX.length();
        if (!validHttp && !validHttps) {
            throw new BlogException(ResultCodeEnum.BAD_REQUEST, "GitHub 链接须以 http:// 或 https:// 开头");
        }
        return trimmed;
    }

    /**
     * 将数据库 {@link UserInfo} 实体转换为严格脱敏的 {@link UserInfoResponse}，并补充未删除博客数量
     *
     * @param userInfo 用户数据库实体
     * @return 脱敏后的用户信息响应对象（严禁包含 password 与 deleteFlag）
     */
    private UserInfoResponse buildUserInfoResponse(UserInfo userInfo) {
        Long blogCount = blogMapper.selectCount(new QueryWrapper<BlogInfo>()
                .eq("user_id", userInfo.getId())
                .eq("delete_flag", Constant.UNDELETED));
        long safeBlogCount = blogCount != null ? blogCount : 0L;

        UserInfoResponse response = new UserInfoResponse();
        response.setId(userInfo.getId());
        response.setUserName(userInfo.getUserName());
        response.setGithubUrl(userInfo.getGithubUrl());
        response.setBlogCount(safeBlogCount);
        response.setCreateTime(userInfo.getCreateTime());
        return response;
    }
}
