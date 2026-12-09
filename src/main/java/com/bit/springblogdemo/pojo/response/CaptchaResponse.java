package com.bit.springblogdemo.pojo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 图形验证码接口响应对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CaptchaResponse {

    /** 本次验证码的唯一查询标识，登录提交时随表单一并回传 */
    private String captchaKey;

    /** 带有 {@code data:image/png;base64,} 前缀的验证码图片 Base64 数据 */
    private String imageBase64;
}
