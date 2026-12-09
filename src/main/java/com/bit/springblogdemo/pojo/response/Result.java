package com.bit.springblogdemo.pojo.response;

import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import lombok.Data;

/**
 * 全局统一接口响应包装类
 *
 * @param <T> 业务载荷数据类型
 */
@Data
public class Result<T> {

    /** 业务状态码，对应 {@link ResultCodeEnum} */
    private int code;

    /** 响应提示信息 */
    private String msg;

    /** 响应业务数据 */
    private T data;

    /**
     * 构造成功响应
     *
     * @param data 业务数据
     * @param <T>  数据类型
     * @return 封装后的成功结果
     */
    public static <T> Result<T> success(T data) {
        Result<T> result = new Result<>();
        result.setCode(ResultCodeEnum.SUCCESS.getCode());
        result.setMsg("成功");
        result.setData(data);
        return result;
    }

    /**
     * 构造通用失败响应（默认状态码 -1）
     *
     * @param msg 失败提示消息
     * @param <T> 数据类型
     * @return 封装后的失败结果
     */
    public static <T> Result<T> fail(String msg) {
        return fail(ResultCodeEnum.FAIL.getCode(), msg);
    }

    /**
     * 构造带指定状态码的失败响应
     *
     * @param code 自定义业务状态码
     * @param msg  失败提示消息
     * @param <T>  数据类型
     * @return 封装后的失败结果
     */
    public static <T> Result<T> fail(int code, String msg) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMsg(msg);
        return result;
    }

    /**
     * 构造带标准枚举状态码的失败响应
     *
     * @param codeEnum 状态码枚举
     * @param msg      失败提示消息
     * @param <T>      数据类型
     * @return 封装后的失败结果
     */
    public static <T> Result<T> fail(ResultCodeEnum codeEnum, String msg) {
        return fail(codeEnum.getCode(), msg);
    }
}
