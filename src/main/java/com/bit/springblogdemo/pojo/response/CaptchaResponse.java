package com.bit.springblogdemo.pojo.response;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 图形验证码响应
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CaptchaResponse {

    /**
     * 验证码一次性校验标识
     */
    private String captchaKey;

    /**
     * Base64 Data URI 格式图片（data:image/png;base64,...）
     */
    private String imageBase64;
}
