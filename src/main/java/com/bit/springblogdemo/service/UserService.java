package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.request.ChangePasswordRequest;
import com.bit.springblogdemo.pojo.request.UserLoginRequest;
import com.bit.springblogdemo.pojo.request.UserProfileUpdateRequest;
import com.bit.springblogdemo.pojo.request.UserRegisterRequest;
import com.bit.springblogdemo.pojo.response.UserInfoResponse;
import com.bit.springblogdemo.pojo.response.UserLoginResponse;
import jakarta.validation.constraints.NotNull;

public interface UserService {
    UserLoginResponse login(UserLoginRequest userLoginRequest);

    UserLoginResponse register(UserRegisterRequest registerRequest);

    UserInfoResponse getUserInfo(@NotNull Integer userId);

    UserInfoResponse getAuthorInfo(@NotNull Integer blogId);

    UserInfoResponse getCurrentUser();

    UserInfoResponse updateProfile(UserProfileUpdateRequest request);

    Boolean changePassword(ChangePasswordRequest request);
}
