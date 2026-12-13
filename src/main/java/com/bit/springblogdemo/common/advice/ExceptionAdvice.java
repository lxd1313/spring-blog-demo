package com.bit.springblogdemo.common.advice;

import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.pojo.response.Result;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@Slf4j
@RestControllerAdvice
public class ExceptionAdvice {

    @ExceptionHandler
    public Result handler(Exception e){
        log.error("发生异常:e",e);
        return Result.fail(e.getMessage());
    }

    @ExceptionHandler
    public Result handler(BlogException e){
        log.error("发生异常:e",e);
        return Result.fail(e.getMessage());
    }

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler
    public Result handler(HandlerMethodValidationException e){
        log.error("发生异常:e",e);
        return Result.fail("参数校验失败");
    }

    /**
     * 静态资源/接口不存在。浏览器会主动请求 /favicon.ico，这里单独处理，
     * 用 warn 级别而不是 error，避免刷屏干扰真正的异常。
     */
    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler
    public Result handler(NoResourceFoundException e){
        log.warn("资源不存在: {} {}", e.getHttpMethod(), e.getResourcePath());
        return Result.fail("资源不存在");
    }
}