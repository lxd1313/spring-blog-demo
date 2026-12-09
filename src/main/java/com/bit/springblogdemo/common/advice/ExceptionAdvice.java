package com.bit.springblogdemo.common.advice;

import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.pojo.response.Result;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局统一异常处理器
 *
 * <p>集中捕获业务异常、参数校验异常、唯一键冲突及兜底系统异常，
 * 避免向前端暴露敏感的内部异常栈或 SQL 错误信息。</p>
 */
@Slf4j
@RestControllerAdvice
public class ExceptionAdvice {

    /**
     * 处理自定义业务异常，并根据业务状态码映射对应 HTTP 状态码
     */
    @ExceptionHandler(BlogException.class)
    public ResponseEntity<Result<Void>> handleBlogException(BlogException e) {
        int code = e.getCode() != null ? e.getCode() : ResultCodeEnum.FAIL.getCode();
        log.warn("业务异常 [code={}]: {}", code, e.getMessage());
        HttpStatus httpStatus = mapHttpStatus(code);
        return ResponseEntity.status(httpStatus).body(Result.fail(code, e.getMessage()));
    }

    /**
     * 处理 JSON 请求体（@RequestBody @Valid）校验失败异常
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        String msg = (fieldError != null && fieldError.getDefaultMessage() != null)
                ? fieldError.getDefaultMessage()
                : "参数校验失败";
        log.warn("请求体参数校验失败: {}", msg);
        return Result.fail(ResultCodeEnum.BAD_REQUEST, msg);
    }

    /**
     * 处理 Controller 方法入参（如 @NotNull Integer blogId）校验失败异常
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(HandlerMethodValidationException.class)
    public Result<Void> handleMethodValidation(HandlerMethodValidationException e) {
        String msg = e.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream())
                .map(error -> error.getDefaultMessage())
                .filter(m -> m != null && !m.isBlank())
                .findFirst()
                .orElse("参数校验失败");
        log.warn("方法参数校验失败: {}", msg);
        return Result.fail(ResultCodeEnum.BAD_REQUEST, msg);
    }

    /**
     * 处理 Jakarta Bean Validation 约束违反异常
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolation(ConstraintViolationException e) {
        String msg = e.getConstraintViolations().stream()
                .map(ConstraintViolation::getMessage)
                .filter(m -> m != null && !m.isBlank())
                .findFirst()
                .orElse("参数校验失败");
        log.warn("约束校验失败: {}", msg);
        return Result.fail(ResultCodeEnum.BAD_REQUEST, msg);
    }

    /**
     * 处理请求参数缺失、类型转换失败或 JSON 解析失败
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            HttpMessageNotReadableException.class
    })
    public Result<Void> handleBadRequest(Exception e) {
        log.warn("请求参数格式不正确: {}", e.getMessage());
        return Result.fail(ResultCodeEnum.BAD_REQUEST, "请求参数格式不正确");
    }

    /**
     * 兜底处理数据库唯一索引冲突（例如并发注册相同用户名），防止泄露底层 SQL 信息
     */
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKey(DuplicateKeyException e) {
        log.warn("数据库唯一索引冲突: {}", e.getMessage());
        return Result.fail(ResultCodeEnum.BAD_REQUEST, "数据已存在，请勿重复提交");
    }

    /**
     * 处理静态资源或页面路径不存在异常（如浏览器自动请求 /favicon.ico），
     * 返回标准 404 而非落入 500 兜底打印红字 ERROR 堆栈
     */
    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ExceptionHandler(NoResourceFoundException.class)
    public Result<Void> handleNoResourceFound(NoResourceFoundException e) {
        log.debug("静态资源不存在: {}", e.getResourcePath());
        return Result.fail(ResultCodeEnum.NOT_FOUND, "请求的资源不存在");
    }

    /**
     * 兜底捕获未知系统异常，后台记录完整堆栈，前端仅返回通用提示
     */
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    @ExceptionHandler(Exception.class)
    public Result<Void> handleUnexpectedException(Exception e) {
        log.error("系统发生未预期异常", e);
        return Result.fail("服务器内部错误，请稍后重试");
    }

    /**
     * 将自定义业务状态码映射为语义一致的 HTTP 状态码
     */
    private HttpStatus mapHttpStatus(int code) {
        if (code == ResultCodeEnum.BAD_REQUEST.getCode()) {
            return HttpStatus.BAD_REQUEST;
        }
        if (code == ResultCodeEnum.UNAUTHORIZED.getCode()) {
            return HttpStatus.UNAUTHORIZED;
        }
        if (code == ResultCodeEnum.FORBIDDEN.getCode()) {
            return HttpStatus.FORBIDDEN;
        }
        if (code == ResultCodeEnum.NOT_FOUND.getCode()) {
            return HttpStatus.NOT_FOUND;
        }
        return HttpStatus.OK;
    }
}
