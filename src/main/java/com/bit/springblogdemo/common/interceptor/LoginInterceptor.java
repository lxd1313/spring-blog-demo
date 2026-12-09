package com.bit.springblogdemo.common.interceptor;

import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.context.LoginUser;
import com.bit.springblogdemo.common.context.UserContext;
import com.bit.springblogdemo.common.enums.ResultCodeEnum;
import com.bit.springblogdemo.common.utils.JwtUtil;
import com.bit.springblogdemo.pojo.response.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 登录鉴权拦截器
 *
 * <p>从 HTTP 请求头 {@code Authorization} 解析 {@code Bearer <token>} 格式的 JWT 令牌：
 * <ul>
 *     <li>校验通过：将用户信息写入 {@link UserContext} 并放行；</li>
 *     <li>校验失败或缺失：直接输出 HTTP 401 与 UTF-8 JSON 响应体并拦截请求；</li>
 *     <li>请求完成后：统一在 {@link #afterCompletion} 中清理 {@link UserContext}，防止 ThreadLocal 泄漏。</li>
 * </ul></p>
 */
@Slf4j
@Component
public class LoginInterceptor implements HandlerInterceptor {

    /** 未登录或登录态失效时的统一提示文案 */
    private static final String UNAUTHORIZED_MSG = "未登录或登录已过期";

    /** JWT 令牌解析校验工具 */
    private final JwtUtil jwtUtil;

    /** Jackson 3 JSON 序列化器，用于直接写出 401 JSON 响应体 */
    private final ObjectMapper objectMapper;

    /**
     * 构造方法注入 JWT 工具与 Jackson 3 ObjectMapper
     *
     * @param jwtUtil      JWT 工具 Bean
     * @param objectMapper Jackson 3 ObjectMapper Bean
     */
    public LoginInterceptor(JwtUtil jwtUtil, ObjectMapper objectMapper) {
        this.jwtUtil = jwtUtil;
        this.objectMapper = objectMapper;
    }

    /**
     * 前置拦截：解析并校验请求头中的 Bearer Token
     *
     * @param request  HTTP 请求对象
     * @param response HTTP 响应对象
     * @param handler  目标处理器
     * @return 校验通过返回 {@code true}，否则写回 401 JSON 并返回 {@code false}
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        // 先清理当前线程可能残留的旧上下文，确保鉴权状态隔离
        UserContext.clear();

        String authorization = request.getHeader(Constant.AUTHORIZATION_HEADER);
        if (authorization == null || !authorization.startsWith(Constant.BEARER_PREFIX)) {
            writeUnauthorizedResponse(response);
            return false;
        }

        String token = authorization.substring(Constant.BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            writeUnauthorizedResponse(response);
            return false;
        }

        LoginUser loginUser = jwtUtil.parseToken(token);
        if (loginUser == null) {
            log.warn("请求被拦截，令牌无效或已过期，路径: {}", request.getRequestURI());
            writeUnauthorizedResponse(response);
            return false;
        }

        // 鉴权成功，写入当前线程上下文供后续业务读取
        UserContext.set(loginUser);
        return true;
    }

    /**
     * 请求处理完成后清理当前线程的 {@link UserContext}，防止线程池复用造成内存泄漏与数据串号
     *
     * @param request  HTTP 请求对象
     * @param response HTTP 响应对象
     * @param handler  目标处理器
     * @param ex       请求处理过程中抛出的异常（若有）
     */
    @Override
    public void afterCompletion(HttpServletRequest request,
                                HttpServletResponse response,
                                Object handler,
                                Exception ex) {
        UserContext.clear();
    }

    /**
     * 直接向客户端写出 HTTP 401 状态码及 UTF-8 编码的统一 JSON 错误响应
     *
     * @param response HTTP 响应对象
     * @throws IOException 写出响应流异常
     */
    private void writeUnauthorizedResponse(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json;charset=UTF-8");
        Result<Void> result = Result.fail(ResultCodeEnum.UNAUTHORIZED.getCode(), UNAUTHORIZED_MSG);
        response.getWriter().write(objectMapper.writeValueAsString(result));
        response.getWriter().flush();
    }
}
