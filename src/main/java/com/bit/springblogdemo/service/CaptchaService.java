package com.bit.springblogdemo.service;

import com.bit.springblogdemo.pojo.response.CaptchaResponse;

/**
 * 图形验证码服务接口
 *
 * <p>提供登录图形验证码生成及一次性校验消费能力，防止自动化脚本爆破与验证码重放。</p>
 */
public interface CaptchaService {

    /**
     * 生成新的 4 位图形验证码并存入限时内存缓存
     *
     * @return 包含验证码唯一标识与 Base64 图像数据的响应对象
     */
    CaptchaResponse generateCaptcha();

    /**
     * 校验并一次性消费指定 Key 对应的验证码
     *
     * <p>读取时不续期且读取后立即从缓存移除，无论校验成功或失败均不可重复使用；
     * 比对时自动去除首尾空白并忽略大小写。</p>
     *
     * @param key  验证码唯一标识
     * @param code 用户输入的验证码文本
     * @return 校验通过返回 {@code true}，缺失、过期或不匹配返回 {@code false}
     */
    boolean verifyAndConsume(String key, String code);
}
