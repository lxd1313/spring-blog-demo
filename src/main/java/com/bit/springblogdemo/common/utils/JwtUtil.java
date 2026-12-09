package com.bit.springblogdemo.common.utils;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.RegisteredPayload;
import cn.hutool.jwt.signers.JWTSigner;
import cn.hutool.jwt.signers.JWTSignerUtil;
import com.bit.springblogdemo.common.config.JwtProperties;
import com.bit.springblogdemo.common.context.LoginUser;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * 基于 Hutool JWT（HS256 算法）的无状态令牌签发与校验工具类
 *
 * <p>负责生成包含 {@code userId}、{@code userName}、签发时间（{@code iat}）
 * 及过期时间（{@code exp}）的 JWT，并在解析时同时校验签名完整性、算法标识与有效期。</p>
 */
@Slf4j
@Component
public class JwtUtil {

    /** JWT 载荷键：用户主键 ID */
    public static final String CLAIM_USER_ID = "userId";

    /** JWT 载荷键：用户名 */
    public static final String CLAIM_USER_NAME = "userName";

    /** 允许的唯一签名算法标识，防止 alg=none 等算法降级攻击 */
    private static final String EXPECTED_ALGORITHM = "HS256";

    /** JWT 配置属性（密钥与过期小时数） */
    private final JwtProperties jwtProperties;

    /**
     * 构造方法注入 JWT 配置属性
     *
     * @param jwtProperties JWT 配置属性 Bean
     */
    public JwtUtil(JwtProperties jwtProperties) {
        this.jwtProperties = jwtProperties;
    }

    /**
     * 按配置的有效期为指定用户签发 HS256 JWT 令牌
     *
     * @param userId   用户主键 ID（非空）
     * @param userName 用户名（非空）
     * @return 签名后的 JWT 字符串
     */
    public String generateToken(Integer userId, String userName) {
        long expireHours = jwtProperties.getExpireHours() > 0 ? jwtProperties.getExpireHours() : 24L;
        Date issuedAt = new Date();
        Date expiresAt = new Date(issuedAt.getTime() + expireHours * 3600L * 1000L);
        return generateToken(userId, userName, issuedAt, expiresAt);
    }

    /**
     * 使用显式签发时间与过期时间签发 HS256 JWT 令牌
     *
     * @param userId    用户主键 ID（非空）
     * @param userName  用户名（非空）
     * @param issuedAt  签发时间（iat）
     * @param expiresAt 过期时间（exp）
     * @return 签名后的 JWT 字符串
     */
    public String generateToken(Integer userId, String userName, Date issuedAt, Date expiresAt) {
        if (userId == null || userName == null || userName.isBlank()) {
            throw new IllegalArgumentException("签发 JWT 失败：userId 与 userName 不能为空");
        }
        if (issuedAt == null || expiresAt == null) {
            throw new IllegalArgumentException("签发 JWT 失败：签发时间与过期时间不能为空");
        }
        JWTSigner signer = buildSigner();
        return JWT.create()
                .setPayload(CLAIM_USER_ID, userId)
                .setPayload(CLAIM_USER_NAME, userName)
                .setIssuedAt(issuedAt)
                .setExpiresAt(expiresAt)
                .setSigner(signer)
                .sign();
    }

    /**
     * 解析并严格校验 JWT 令牌
     *
     * <p>依次验证：格式可解析 -> 头部算法为 HS256 -> 存在过期时间声明 ->
     * 签名合法（{@code verify()}）-> 未过期（{@code validate(0)}）-> 载荷包含有效用户信息。</p>
     *
     * @param token 待校验的 JWT 字符串
     * @return 校验通过时返回 {@link LoginUser}，任意校验失败或异常时返回 {@code null}
     */
    public LoginUser parseToken(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            JWT jwt = JWT.of(token.trim());
            // 先校验原始 Header 中的算法声明，拒绝 alg=none 或非 HS256 伪造令牌
            String algorithm = jwt.getAlgorithm();
            if (!EXPECTED_ALGORITHM.equalsIgnoreCase(algorithm)) {
                return null;
            }
            // 强制要求存在 exp 过期时间声明，防止无过期时间令牌永久有效
            if (jwt.getPayload(RegisteredPayload.EXPIRES_AT) == null) {
                return null;
            }
            // 绑定服务端 HS256 签名器，并同时执行签名校验（verify）与有效期校验（validate(0)）
            jwt.setSigner(buildSigner());
            if (!jwt.verify() || !jwt.validate(0)) {
                return null;
            }
            Integer userId = jwt.getPayloads().getInt(CLAIM_USER_ID);
            String userName = jwt.getPayloads().getStr(CLAIM_USER_NAME);
            if (userId == null || userName == null || userName.isBlank()) {
                return null;
            }
            return new LoginUser(userId, userName);
        } catch (Exception e) {
            // 仅记录告警级别原因，不输出原始令牌明文
            log.warn("JWT 解析或校验失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 根据配置密钥构建 HS256 签名器
     *
     * @return HS256 签名器实例
     */
    private JWTSigner buildSigner() {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT 签名密钥未配置");
        }
        return JWTSignerUtil.hs256(secret.getBytes(StandardCharsets.UTF_8));
    }
}
