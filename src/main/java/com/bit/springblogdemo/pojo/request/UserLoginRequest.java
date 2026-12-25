package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import org.hibernate.validator.constraints.Length;

@Data
public class UserLoginRequest {
    @NotBlank(message = "用户名不能为空")
    @Length(max = 50, message = "用户名长度不能超过50个字符")
    private String userName;
    @NotBlank(message = "密码不能为空")
    @Length(max = 32, message = "密码长度不能超过32个字符")
    private String password;
    @NotBlank(message = "验证码标识不能为空")
    private String captchaKey;
    @NotBlank(message = "请输入验证码")
    @Length(max = 10, message = "验证码格式不正确")
    private String captchaCode;
}
