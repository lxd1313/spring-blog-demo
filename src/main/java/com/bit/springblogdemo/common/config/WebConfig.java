package com.bit.springblogdemo.common.config;

import com.bit.springblogdemo.common.interceptor.LoginInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Spring MVC 全局 Web 配置类
 *
 * <p>负责注册登录鉴权拦截器并配置公开接口与静态资源白名单，
 * 同时将根路径 {@code /} 转发至静态入口页 {@code /index.html}。</p>
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** 登录鉴权拦截器 */
    private final LoginInterceptor loginInterceptor;

    /**
     * 构造方法注入登录拦截器
     *
     * @param loginInterceptor 登录鉴权拦截器 Bean
     */
    public WebConfig(LoginInterceptor loginInterceptor) {
        this.loginInterceptor = loginInterceptor;
    }

    /**
     * 注册全局登录拦截器，默认拦截所有路径，仅放行登录注册验证码及前端静态资源
     *
     * @param registry 拦截器注册器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/user/login",
                        "/user/register",
                        "/user/captcha",
                        "/error",
                        "/",
                        "/*.html",
                        "/css/**",
                        "/js/**",
                        "/img/**",
                        "/favicon.ico"
                );
    }

    /**
     * 配置默认视图控制器，访问根路径 {@code /} 时直接内部转发到 {@code /index.html}
     *
     * @param registry 视图控制器注册器
     */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
    }
}
