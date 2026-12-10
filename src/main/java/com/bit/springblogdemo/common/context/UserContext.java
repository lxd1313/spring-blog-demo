package com.bit.springblogdemo.common.context;

import com.bit.springblogdemo.common.exception.BlogException;

/**
 * 当前登录用户上下文
 *
 * <p>基于 {@link ThreadLocal} 保存当前请求的用户 id，由 {@code LoginInterceptor} 在
 * preHandle 中写入、afterCompletion 中清理，业务层通过 {@link #get()} 直接取用，
 * 不必在每个方法上都传 userId 参数。</p>
 *
 * <p>注意：只能在处理请求的线程内使用，异步线程（如 @Async、CompletableFuture）里取不到。</p>
 */
public final class UserContext {

    private static final ThreadLocal<Integer> USER_ID_HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    /**
     * 保存当前登录用户 id
     *
     * @param userId 用户 id
     */
    public static void set(Integer userId) {
        USER_ID_HOLDER.set(userId);
    }

    /**
     * 获取当前登录用户 id
     *
     * @return 用户 id，未登录时为 null
     */
    public static Integer get() {
        return USER_ID_HOLDER.get();
    }

    /**
     * 获取当前登录用户 id，未登录直接抛业务异常
     *
     * @return 用户 id
     * @throws BlogException 未登录时抛出
     */
    public static Integer require() {
        Integer userId = USER_ID_HOLDER.get();
        if (userId == null) {
            throw new BlogException("用户未登录");
        }
        return userId;
    }

    /**
     * 清理上下文，务必在请求结束时调用，否则线程复用会造成用户信息串号
     */
    public static void clear() {
        USER_ID_HOLDER.remove();
    }
}
