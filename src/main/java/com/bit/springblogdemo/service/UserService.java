package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;

public interface UserService {
    UserLoginResponse login(UserLoginRequest userLoginRequest);
}
