package com.bit.springblogdemo.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 鉴权配置属性绑定类
 *
 * <p>读取 {@code application.yaml} 中前缀为 {@code blog.jwt} 的配置项，
 * 用于控制 JWT 签名密钥与令牌有效期。</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "blog.jwt")
public class JwtProperties {

    /** HS256 签名密钥（生产环境建议通过环境变量覆盖为高强度随机字符串） */
    private String secret = "spring-blog-demo-local-dev-jwt-secret-key-2026";

    /** JWT 令牌默认有效期（单位：小时），默认 24 小时 */
    private long expireHours = 24L;
}
