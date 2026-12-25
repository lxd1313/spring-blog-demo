package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.response.CaptchaResponse;

/**
 * 图形验证码服务
 */
public interface CaptchaService {

    /**
     * 生成一次性图形验证码
     *
     * @return 包含 captchaKey 与 Base64 图片的响应
     */
    CaptchaResponse generateCaptcha();

    /**
     * 校验并消费图形验证码（一次性有效，不区分大小写）
     *
     * @param captchaKey  验证码标识
     * @param captchaCode 用户输入的验证码
     */
    void verifyAndConsume(String captchaKey, String captchaCode);
}
