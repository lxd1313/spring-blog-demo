package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 用户登录请求参数对象
 */
@Data
public class UserLoginRequest {

    /** 登录用户名，必填 */
    @NotBlank(message = "用户名不能为空")
    private String userName;

    /** 登录密码，必填 */
    @NotBlank(message = "密码不能为空")
    private String password;

    /** 图形验证码唯一标识 Key，必填 */
    @NotBlank(message = "验证码标识不能为空")
    private String captchaKey;

    /** 用户输入的图形验证码文本，必填 */
    @NotBlank(message = "验证码不能为空")
    private String captchaCode;
}
