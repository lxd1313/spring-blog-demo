package com.bit.springblogdemo.common.advice;

import com.bit.springblogdemo.pojo.response.Result;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import tools.jackson.databind.ObjectMapper;

/**
 * 全局统一响应体封装处理器
 *
 * <p>自动将 Controller 返回的普通对象包装为 {@link Result#success(Object)}，
 * 对已包装的 {@link Result} 及二进制资源直接透传。</p>
 */
@RestControllerAdvice
public class ResponseAdvice implements ResponseBodyAdvice<Object> {

    /** Spring Boot 4 默认提供的 Jackson 3 ObjectMapper */
    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public boolean supports(MethodParameter returnType, Class converterType) {
        return true;
    }

    @Override
    public @Nullable Object beforeBodyWrite(@Nullable Object body,
                                            MethodParameter returnType,
                                            MediaType selectedContentType,
                                            Class selectedConverterType,
                                            ServerHttpRequest request,
                                            ServerHttpResponse response) {
        // 已是统一 Result 结构或二进制流/静态资源时直接透传，避免重复包装
        if (body instanceof Result<?> || body instanceof byte[] || body instanceof Resource) {
            return body;
        }
        // String 类型由 StringHttpMessageConverter 处理，需手动序列化并显式标记 JSON 响应头
        if (body instanceof String) {
            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            return objectMapper.writeValueAsString(Result.success(body));
        }
        return Result.success(body);
    }
}
