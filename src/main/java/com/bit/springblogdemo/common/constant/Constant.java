package com.bit.springblogdemo.common.constant;

/**
 * 全局常量
 *
 * <p>统一收口各类魔法值，避免散落在业务代码里。</p>
 */
public final class Constant {

    /* ==================== 逻辑删除 ==================== */

    /**
     * delete_flag：已删除
     */
    public static final int DELETED = 1;

    /**
     * delete_flag：未删除
     */
    public static final int UNDELETED = 0;

    /* ==================== JWT ==================== */

    /**
     * JWT 签名密钥，长度必须 &gt;= 32 字节，否则启动抛 WeakKeyException
     */
    public static final String JWT_SECRET = "bitc-java-blog-demo-secret-key-0123456789";

    /**
     * JWT 有效期：2 小时（毫秒）
     */
    public static final long JWT_EXPIRATION = 2 * 60 * 60 * 1000L;

    /**
     * 携带 token 的请求头名称
     */
    public static final String TOKEN_HEADER = "Authorization";

    /**
     * token 前缀，注意后面有一个空格
     */
    public static final String TOKEN_PREFIX = "Bearer ";

    /**
     * JWT 自定义声明：用户 id
     */
    public static final String CLAIM_USER_ID = "userId";

    /**
     * JWT 自定义声明：用户名
     */
    public static final String CLAIM_USER_NAME = "userName";

    private Constant() {
    }
}
