package com.bit.springblogdemo.common.exception;

import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 博客系统自定义业务异常
 *
 * <p>用于在 Service 层主动抛出可预期的业务错误（如验证码错误、越权操作、资源不存在等），
 * 并由全局异常处理器转换为统一 {@code Result} JSON 响应。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class BlogException extends RuntimeException {

    /** 业务状态码（默认 -1，可选 400/401/403/404） */
    private Integer code;

    /** 面向调用方的友好错误消息 */
    private String message;

    /**
     * 兼容旧版三参构造
     */
    public BlogException(String message, String message1, Integer code) {
        super(message);
        this.message = message1;
        this.code = code;
    }

    /**
     * 按通用失败码（-1）构造业务异常
     *
     * @param message 错误提示信息
     */
    public BlogException(String message) {
        super(message);
        this.code = ResultCodeEnum.FAIL.getCode();
        this.message = message;
    }

    /**
     * 按指定数值状态码构造业务异常
     *
     * @param code    状态码
     * @param message 错误提示信息
     */
    public BlogException(Integer code, String message) {
        super(message);
        this.code = code;
        this.message = message;
    }

    /**
     * 按标准状态码枚举构造业务异常
     *
     * @param codeEnum 状态码枚举
     * @param message  错误提示信息
     */
    public BlogException(ResultCodeEnum codeEnum, String message) {
        super(message);
        this.code = codeEnum.getCode();
        this.message = message;
    }
}
