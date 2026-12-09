package com.bit.springblogdemo.pojo.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 用户注册请求参数对象
 */
@Data
public class UserRegisterRequest {

    /** 用户名，必填，长度 2 到 32 个字符 */
    @NotBlank(message = "用户名不能为空")
    @Size(min = 2, max = 32, message = "用户名长度须在 2 到 32 个字符之间")
    private String userName;

    /** 登录密码，必填，长度 4 到 64 个字符 */
    @NotBlank(message = "密码不能为空")
    @Size(min = 4, max = 64, message = "密码长度须在 4 到 64 个字符之间")
    private String password;

    /** 确认密码，必填，须与登录密码保持一致 */
    @NotBlank(message = "确认密码不能为空")
    private String confirmPassword;

    /** 可选 GitHub/Gitee 个人主页链接，非空时须以 http:// 或 https:// 开头 */
    @Size(max = 128, message = "GitHub 链接长度不能超过 128 个字符")
    @Pattern(regexp = "^(\\s*|\\s*https?://.+)$", message = "GitHub 链接须以 http:// 或 https:// 开头")
    private String githubUrl;
}
