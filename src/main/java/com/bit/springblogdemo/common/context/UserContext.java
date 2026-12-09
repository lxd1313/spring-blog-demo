package com.bit.springblogdemo.common.context;

/**
 * 基于 {@link ThreadLocal} 的当前请求登录用户上下文工具类
 *
 * <p>在请求进入拦截器验签通过后通过 {@link #set(LoginUser)} 写入用户信息，
 * 供下游 Controller 与 Service 层读取；请求结束时必须在 {@code afterCompletion}
 * 中调用 {@link #clear()} 清理，防止线程池复用导致的内存泄漏与跨请求串号。</p>
 */
public final class UserContext {

    /** 绑定当前处理线程的登录用户对象 */
    private static final ThreadLocal<LoginUser> USER_HOLDER = new ThreadLocal<>();

    /**
     * 私有构造方法，禁止外部实例化工具类
     */
    private UserContext() {
    }

    /**
     * 设置当前线程的登录用户信息；当传入 {@code null} 时自动清理上下文
     *
     * @param user 登录用户对象
     */
    public static void set(LoginUser user) {
        if (user == null) {
            USER_HOLDER.remove();
            return;
        }
        USER_HOLDER.set(user);
    }

    /**
     * 获取当前线程绑定的登录用户信息
     *
     * @return 登录用户对象，未登录时返回 {@code null}
     */
    public static LoginUser get() {
        return USER_HOLDER.get();
    }

    /**
     * 获取当前登录用户的主键 ID
     *
     * @return 用户 ID，未登录时返回 {@code null}
     */
    public static Integer getUserId() {
        LoginUser user = USER_HOLDER.get();
        return user != null ? user.getUserId() : null;
    }

    /**
     * 获取当前登录用户的用户名
     *
     * @return 用户名，未登录时返回 {@code null}
     */
    public static String getUserName() {
        LoginUser user = USER_HOLDER.get();
        return user != null ? user.getUserName() : null;
    }

    /**
     * 清理当前线程的登录用户上下文，释放 ThreadLocal 引用
     */
    public static void clear() {
        USER_HOLDER.remove();
    }
}
