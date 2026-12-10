package com.bit.springblogdemo.common.utils;

import com.bit.springblogdemo.common.constant.Constant;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类（静态方法），基于 jjwt 0.13.x 实现，签名算法 HS256
 *
 * <p>密钥与有效期见 {@link Constant#JWT_SECRET}、{@link Constant#JWT_EXPIRATION}。</p>
 */
@Slf4j
public final class JwtUtil {

    /**
     * 由密钥字符串生成的 SecretKey，类加载时初始化一次
     */
    private static final SecretKey KEY =
            Keys.hmacShaKeyFor(Constant.JWT_SECRET.getBytes(StandardCharsets.UTF_8));

    private JwtUtil() {
    }

    /**
     * 生成 token
     *
     * @param userId   用户 id
     * @param userName 用户名，可为 null
     * @return 紧凑格式的 token 字符串
     */
    public static String generateToken(Integer userId, String userName) {
        Map<String, Object> claims = new HashMap<>();
        if (userId != null) {
            claims.put(Constant.CLAIM_USER_ID, userId);
        }
        if (userName != null) {
            claims.put(Constant.CLAIM_USER_NAME, userName);
        }

        Date now = new Date();
        return Jwts.builder()
                .claims(claims)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + Constant.JWT_EXPIRATION))
                .signWith(KEY)
                .compact();
    }

    /**
     * 从 token 中取出用户 id，供登录拦截器使用
     *
     * @param token 合法 token
     * @return 用户 id，不存在时返回 null
     */
    public static Integer getUserId(String token) {
        Object value = Jwts.parser()
                .verifyWith(KEY)
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .get(Constant.CLAIM_USER_ID);
        return value == null ? null : Integer.valueOf(value.toString());
    }

    /**
     * 校验 token 是否合法（签名正确且未过期）
     *
     * @param token 待校验的 token
     * @return true 表示合法
     */
    public static boolean verify(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            Jwts.parser()
                    .verifyWith(KEY)
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            log.error("JWT 校验失败：{}", e.getMessage());
            return false;
        }
    }
}
