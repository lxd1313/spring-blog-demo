package com.bit.springblogdemo.common.constant;

/**
 * 系统通用业务常量定义
 */
public class Constant {

    /**
     * 逻辑删除状态：已删除
     */
    public static final int DELETED = 1;

    /**
     * 逻辑删除状态：未删除
     */
    public static final int UNDELETED = 0;

    /**
     * HTTP 认证请求头名称
     */
    public static final String AUTHORIZATION_HEADER = "Authorization";

    /**
     * Bearer 令牌标准前缀
     */
    public static final String BEARER_PREFIX = "Bearer ";

    /**
     * 博客列表摘要最大展示字符数
     */
    public static final int BLOG_SUMMARY_MAX_LENGTH = 120;
}
