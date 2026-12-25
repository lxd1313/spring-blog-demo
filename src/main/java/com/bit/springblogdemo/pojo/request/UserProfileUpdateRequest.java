package com.bit.springblogdemo.pojo.request;

import lombok.Data;
import org.hibernate.validator.constraints.Length;

/**
 * 个人资料更新请求参数
 */
@Data
public class UserProfileUpdateRequest {

    @Length(max = 32, message = "展示昵称不能超过32个字符")
    private String nickname;

    @Length(max = 128, message = "仓库地址不能超过128个字符")
    private String githubUrl;

    @Length(max = 200, message = "个人简介不能超过200个字符")
    private String bio;
}
