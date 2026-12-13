package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.BeanTransfer;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.mapper.BlogMapper;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.BlogInfo;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import com.bit.springblogdemo.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Slf4j
@Service("userService")
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;
    @Autowired
    private BlogMapper blogMapper;

    @Override
    public UserLoginResponse login(UserLoginRequest userLoginRequest) {

        UserInfo userInfo = getUserInfoByName(userLoginRequest.getUserName());

        if (userInfo == null){
            log.info("用户名不存在: {}", userLoginRequest.getUserName());
            throw new BlogException("用户名不存在");
        }

        if (!userInfo.getPassword().equals(userLoginRequest.getPassword())){
            log.info("密码错误: {}", userLoginRequest.getUserName());
            throw new BlogException("密码错误");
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
        return BeanTransfer.trans(userInfo);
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
        return BeanTransfer.trans(userInfo);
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
