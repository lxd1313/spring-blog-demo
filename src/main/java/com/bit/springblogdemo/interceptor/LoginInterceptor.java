package com.bit.springblogdemo.interceptor;

import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.pojo.response.Result;
import jakarta.servlet.DispatcherType;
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
import java.util.Set;

/**
 * 强制登录与可选认证拦截器
 *
 * <p>校验请求头 {@code Authorization: Bearer <token>}：</p>
 * <ul>
 *     <li>对只读公开接口（{@link #OPTIONAL_AUTH_GET_PATHS}）：若带合法 token 则注入 {@link UserContext}，
 *     无 token 或 token 失效则按游客放行</li>
 *     <li>对受保护接口：没有 token、token 被篡改或已过期 → 直接返回 HTTP 401，不再进入 Controller</li>
 *     <li>校验通过 → 把 userId 写入 {@link UserContext}，业务层直接取用</li>
 * </ul>
 *
 * <p>注册见 {@code WebMvcConfig}，放行路径在那边配置。</p>
 */
@Slf4j
@Component
public class LoginInterceptor implements HandlerInterceptor {

    /**
     * 游客可只读访问的 GET 接口路径（若携带合法 token 仍会解析注入 UserContext）
     */
    private static final Set<String> OPTIONAL_AUTH_GET_PATHS = Set.of(
            "/blog/getList",
            "/blog/getPage",
            "/blog/getBlogDetail",
            "/blog/archive",
            "/category/list",
            "/tag/list",
            "/user/getAuthorInfo",
            "/user/getUserInfo"
    );

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 跨域预检请求及 SSE 异步派发直接放行（异步初始请求已在 REQUEST 阶段完成鉴权）
        if (HttpMethod.OPTIONS.matches(request.getMethod())
                || request.getDispatcherType() == DispatcherType.ASYNC) {
            return true;
        }

        String token = resolveToken(request.getHeader(Constant.TOKEN_HEADER));
        boolean optionalAuth = isOptionalAuthGetRequest(request);

        if (token != null && JwtUtil.verify(token)) {
            UserContext.set(JwtUtil.getUserId(token));
            return true;
        }

        if (optionalAuth) {
            return true;
        }

        if (token == null) {
            log.warn("拦截未登录请求: {} {}", request.getMethod(), request.getRequestURI());
            writeUnauthorized(response, "用户未登录");
            return false;
        }

        log.warn("拦截 token 非法请求: {} {}", request.getMethod(), request.getRequestURI());
        writeUnauthorized(response, "登录已过期或 token 非法，请重新登录");
        return false;
    }

    private boolean isOptionalAuthGetRequest(HttpServletRequest request) {
        if (!HttpMethod.GET.matches(request.getMethod())) {
            return false;
        }
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        return OPTIONAL_AUTH_GET_PATHS.contains(uri);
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
