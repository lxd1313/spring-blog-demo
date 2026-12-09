package com.bit.springblogdemo.pojo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 用户登录成功响应对象
 *
 * <p>返回无状态 JWT 访问令牌及脱敏后的当前用户信息。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserLoginResponse {

    /** 服务端签发的 HS256 JWT 访问令牌 */
    private String token;

    /** 脱敏后的当前登录用户信息（不含密码与删除标记） */
    private UserInfoResponse userInfo;
}
