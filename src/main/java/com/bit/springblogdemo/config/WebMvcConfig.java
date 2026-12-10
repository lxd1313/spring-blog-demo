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
                // 放行：登录接口、Spring Boot 的错误转发、静态资源
                .excludePathPatterns(
                        "/user/login",
                        "/error",
                        "/static/**",
                        "/favicon.ico"
                );
    }
}
