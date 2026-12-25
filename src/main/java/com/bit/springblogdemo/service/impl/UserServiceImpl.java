package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.BeanTransfer;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.common.utils.MD5Utils;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.ChangePasswordRequest;
import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.request.UserProfileUpdateRequest;
import com.bit.springblogdemo.pojo.request.UserRegisterRequest;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import com.bit.springblogdemo.service.CaptchaService;
import com.bit.springblogdemo.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service("userService")
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private BlogMapper blogMapper;
    @Autowired
    private CaptchaService captchaService;

    @Override
    public UserLoginResponse login(UserLoginRequest userLoginRequest) {
        captchaService.verifyAndConsume(userLoginRequest.getCaptchaKey(), userLoginRequest.getCaptchaCode());

        String userName = userLoginRequest.getUserName().trim();
        UserInfo userInfo = getUserInfoByName(userName);

        if (userInfo == null){
            log.info("用户名不存在: {}", userName);
            throw new BlogException("用户名不存在");
        }

//        if (!userInfo.getPassword().equals(userLoginRequest.getPassword())){
//            log.info("密码错误: {}", userLoginRequest.getUserName());
//            throw new BlogException("密码错误");
//        }
        if (!MD5Utils.verify(userLoginRequest.getPassword(), userInfo.getPassword())){
            log.info("密码错误: {}", userName);
            throw new BlogException("密码错误");
        }

        String token = JwtUtil.generateToken(userInfo.getId(), userInfo.getUserName());

        return new UserLoginResponse(token, userInfo.getId());
    }

    @Override
    public UserLoginResponse register(UserRegisterRequest registerRequest) {
        captchaService.verifyAndConsume(registerRequest.getCaptchaKey(), registerRequest.getCaptchaCode());

        if (!registerRequest.getPassword().equals(registerRequest.getConfirmPassword())) {
            throw new BlogException("两次输入的密码不一致");
        }

        String githubUrl = normalizeAndValidateGithubUrl(registerRequest.getGithubUrl());
        String userName = registerRequest.getUserName().trim();
        String nickname = trimToNull(registerRequest.getNickname());

        UserInfo existing = getUserInfoByName(userName);
        if (existing != null) {
            throw new BlogException("用户名已存在");
        }

        UserInfo userInfo = new UserInfo();
        userInfo.setUserName(userName);
        userInfo.setPassword(MD5Utils.encrypt(registerRequest.getPassword()));
        userInfo.setNickname(nickname);
        userInfo.setGithubUrl(githubUrl);

        try {
            userMapper.insert(userInfo);
        } catch (DuplicateKeyException e) {
            throw new BlogException("用户名已存在");
        }

        String token = JwtUtil.generateToken(userInfo.getId(), userInfo.getUserName());
        return new UserLoginResponse(token, userInfo.getId());
    }

    @Override
    public UserInfoResponse getUserInfo(Integer userId) {
        UserInfo userInfo = getUserInfoById(userId);
        if (userInfo == null) {
            throw new BlogException("用户不存在");
        }
        return buildUserInfoResponse(userInfo);
    }

    @Override
    public UserInfoResponse getAuthorInfo(Integer blogId) {
        BlogInfo blogInfo = getBlogInfoById(blogId);
        if (blogInfo == null) {
            throw new BlogException("博客不存在");
        }
        UserInfo userInfo = getUserInfoById(blogInfo.getUserId());
        if (userInfo == null) {
            throw new BlogException("作者不存在");
        }
        return buildUserInfoResponse(userInfo);
    }

    @Override
    public UserInfoResponse getCurrentUser() {
        return getUserInfo(UserContext.require());
    }

    @Override
    public UserInfoResponse updateProfile(UserProfileUpdateRequest request) {
        Integer userId = UserContext.require();
        UserInfo current = getUserInfoById(userId);
        if (current == null) {
            throw new BlogException("用户不存在");
        }

        String githubUrl = normalizeAndValidateGithubUrl(request.getGithubUrl());
        String nickname = trimToNull(request.getNickname());
        String bio = trimToNull(request.getBio());

        // 使用 LambdaUpdateWrapper 显式 set，确保传入 null 时可将对应列清空
        LambdaUpdateWrapper<UserInfo> updateWrapper = new LambdaUpdateWrapper<UserInfo>()
                .eq(UserInfo::getId, userId)
                .eq(UserInfo::getDeleteFlag, Constant.UNDELETED)
                .set(UserInfo::getNickname, nickname)
                .set(UserInfo::getGithubUrl, githubUrl)
                .set(UserInfo::getBio, bio);
        userMapper.update(null, updateWrapper);

        UserInfo refreshed = getUserInfoById(userId);
        return buildUserInfoResponse(refreshed);
    }

    @Override
    public Boolean changePassword(ChangePasswordRequest request) {
        Integer userId = UserContext.require();
        UserInfo userInfo = getUserInfoById(userId);
        if (userInfo == null) {
            throw new BlogException("用户不存在");
        }
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BlogException("两次输入的新密码不一致");
        }
        if (!MD5Utils.verify(request.getOldPassword(), userInfo.getPassword())) {
            throw new BlogException("原密码错误");
        }
        if (MD5Utils.verify(request.getNewPassword(), userInfo.getPassword())) {
            throw new BlogException("新密码不能与原密码相同");
        }

        LambdaUpdateWrapper<UserInfo> updateWrapper = new LambdaUpdateWrapper<UserInfo>()
                .eq(UserInfo::getId, userId)
                .eq(UserInfo::getDeleteFlag, Constant.UNDELETED)
                .set(UserInfo::getPassword, MD5Utils.encrypt(request.getNewPassword()));
        return userMapper.update(null, updateWrapper) > 0;
    }

    private UserInfoResponse buildUserInfoResponse(UserInfo userInfo) {
        UserInfoResponse response = BeanTransfer.trans(userInfo);
        BlogMapper.AuthorBlogStats stats = blogMapper.selectAuthorStats(userInfo.getId());
        response.setBlogCount(stats != null && stats.getBlogCount() != null ? stats.getBlogCount() : 0L);
        response.setTotalViews(stats != null && stats.getTotalViews() != null ? stats.getTotalViews() : 0L);
        response.setTotalWords(stats != null && stats.getTotalWords() != null ? stats.getTotalWords() : 0L);
        return response;
    }

    private String normalizeAndValidateGithubUrl(String githubUrl) {
        String trimmed = trimToNull(githubUrl);
        if (trimmed == null) {
            return null;
        }
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw new BlogException("仓库地址需以 http:// 或 https:// 开头");
        }
        return trimmed;
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public UserInfo getUserInfoByName(String userName) {
        UserInfo userInfo = userMapper.selectOne(new LambdaQueryWrapper<UserInfo>()
                .eq(UserInfo::getUserName, userName)
                .eq(UserInfo::getDeleteFlag, Constant.UNDELETED));
        return userInfo;
    }

    public UserInfo getUserInfoById(Integer userId) {
        UserInfo userInfo = userMapper.selectOne(new LambdaQueryWrapper<UserInfo>()
                .eq(UserInfo::getId, userId)
                .eq(UserInfo::getDeleteFlag, Constant.UNDELETED));
        return userInfo;
    }

    public BlogInfo getBlogInfoById(Integer blogId) {
        BlogInfo blogInfo = blogMapper.selectOne(new LambdaQueryWrapper<BlogInfo>()
                .eq(BlogInfo::getId, blogId)
                .eq(BlogInfo::getDeleteFlag, Constant.UNDELETED));
        return blogInfo;
    }
}
