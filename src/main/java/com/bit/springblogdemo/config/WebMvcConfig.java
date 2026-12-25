package com.bit.springblogdemo.config;

import com.bit.springblogdemo.interceptor.LoginInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：注册登录拦截器
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Autowired
    private LoginInterceptor loginInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                // 拦截全部接口
                .addPathPatterns("/**")
                // 放行：登录/注册/验证码接口、Spring Boot 的错误转发、静态资源
                // 只读公开接口由 LoginInterceptor 的可选认证白名单处理，保证登录态访问时仍能解析 UserContext
                .excludePathPatterns(
                        "/user/login",
                        "/user/register",
                        "/user/captcha",
                        "/error",
                        // 静态页面与资源（static 目录下的文件直接以根路径访问）
                        "/",
                        "/*.html",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/favicon.ico"
                );
    }
}
