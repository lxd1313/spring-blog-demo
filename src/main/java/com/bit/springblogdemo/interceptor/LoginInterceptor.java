package com.bit.springblogdemo.interceptor;

import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.pojo.response.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

/**
 * 强制登录拦截器
 *
 * <p>校验请求头 {@code Authorization: Bearer <token>}：</p>
 * <ul>
 *     <li>没有 token、token 被篡改或已过期 → 直接返回 HTTP 401，不再进入 Controller</li>
 *     <li>校验通过 → 把 userId 写入 {@link UserContext}，业务层直接取用</li>
 * </ul>
 *
 * <p>注册见 {@code WebMvcConfig}，放行路径在那边配置。</p>
 */
@Slf4j
@Component
public class LoginInterceptor implements HandlerInterceptor {

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 跨域预检请求不带 token，直接放行
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }

        String token = resolveToken(request.getHeader(Constant.TOKEN_HEADER));
        if (token == null) {
            log.warn("拦截未登录请求: {} {}", request.getMethod(), request.getRequestURI());
            writeUnauthorized(response, "用户未登录");
            return false;
        }

        if (!JwtUtil.verify(token)) {
            log.warn("拦截 token 非法请求: {} {}", request.getMethod(), request.getRequestURI());
            writeUnauthorized(response, "登录已过期或 token 非法，请重新登录");
            return false;
        }

        UserContext.set(JwtUtil.getUserId(token));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                @Nullable Exception ex) {
        // 线程池复用线程，必须清理，否则会把上一个请求的用户信息带给下一个请求
        UserContext.clear();
    }

    /**
     * 从 Authorization 请求头中取出 token，兼容不带 Bearer 前缀的写法
     *
     * @param headerValue Authorization 头的值
     * @return token 本体，缺失时返回 null
     */
    private String resolveToken(@Nullable String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            return null;
        }
        String value = headerValue.trim();
        String token = value.startsWith(Constant.TOKEN_PREFIX)
                ? value.substring(Constant.TOKEN_PREFIX.length()).trim()
                : value;
        return token.isEmpty() ? null : token;
    }

    /**
     * 输出 401 响应，响应体沿用统一返回格式 {@link Result}
     */
    private void writeUnauthorized(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(Result.fail(msg)));
    }
}
