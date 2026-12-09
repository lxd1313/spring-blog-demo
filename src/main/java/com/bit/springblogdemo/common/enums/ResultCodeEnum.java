package com.bit.springblogdemo.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 接口统一业务状态码枚举
 */
@AllArgsConstructor
@Getter
public enum ResultCodeEnum {

    /** 请求处理成功 */
    SUCCESS(200),
    /** 通用业务失败 */
    FAIL(-1),
    /** 请求参数校验失败或格式错误 */
    BAD_REQUEST(400),
    /** 未登录或 JWT 令牌无效/已过期 */
    UNAUTHORIZED(401),
    /** 已登录但无权操作目标资源（例如尝试编辑或删除他人博客/评论） */
    FORBIDDEN(403),
    /** 目标资源不存在或已被删除 */
    NOT_FOUND(404);

    /** 响应状态码数值 */
    private final int code;
}
