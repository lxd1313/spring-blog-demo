package com.bit.springblogdemo.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.mapper.UserMapper;
import com.bit.springblogdemo.pojo.dataobject.UserInfo;
import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import com.bit.springblogdemo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service("userService")
public class UserServiceImpl implements UserService {

    @Autowired
    private UserMapper userMapper;

    @Override
    public UserLoginResponse login(UserLoginRequest userLoginRequest) {
        UserInfo userInfo = userMapper.selectOne(new LambdaQueryWrapper<UserInfo>()
                .eq(UserInfo::getUserName, userLoginRequest.getUserName())
                .eq(UserInfo::getDeleteFlag, Constant.UNDELETED));

        if (userInfo == null || userInfo.getId() < 0){
            throw new BlogException("用户名不存在");
        }

        if (!userInfo.getPassword().equals(userLoginRequest.getPassword())){
            throw new BlogException("密码错误");
        }

        String token = JwtUtil.generateToken(userInfo.getId(), userInfo.getUserName());

        return new UserLoginResponse(token, userInfo.getId());
    }
}
