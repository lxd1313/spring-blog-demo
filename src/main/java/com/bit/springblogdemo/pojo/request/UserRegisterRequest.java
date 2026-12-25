package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

/**
 * 用户注册请求参数
 */
@Data
public class UserRegisterRequest {

    @NotBlank(message = "用户名不能为空")
    @Length(min = 2, max = 50, message = "用户名长度需在2到50个字符之间")
    @Pattern(regexp = "^[a-zA-Z0-9_@.-]+$", message = "用户名仅支持字母、数字及 _ @ . -")
    private String userName;

    @NotBlank(message = "密码不能为空")
    @Length(min = 6, max = 32, message = "密码长度需在6到32个字符之间")
    private String password;

    @NotBlank(message = "确认密码不能为空")
    private String confirmPassword;

    @Length(max = 32, message = "展示昵称不能超过32个字符")
    private String nickname;

    @Length(max = 128, message = "仓库地址不能超过128个字符")
    private String githubUrl;

    @NotBlank(message = "验证码标识不能为空")
    private String captchaKey;

    @NotBlank(message = "请输入验证码")
    @Length(max = 10, message = "验证码格式不正确")
    private String captchaCode;
}
