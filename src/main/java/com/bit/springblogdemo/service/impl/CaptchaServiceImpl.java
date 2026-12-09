package com.bit.springblogdemo.service.impl;

import cn.hutool.cache.CacheUtil;
import cn.hutool.cache.impl.TimedCache;
import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import com.bit.springblogdemo.pojo.response.CaptchaResponse;
import com.bit.springblogdemo.service.CaptchaService;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 基于 Hutool {@link LineCaptcha} 与 {@link TimedCache} 的图形验证码服务实现类
 *
 * <p>采用定时清理的内存缓存保存验证码，支持一次性消费与过期自动失效，
 * 并在 Spring 容器销毁时主动停止后台清理任务。</p>
 */
@Service
public class CaptchaServiceImpl implements CaptchaService, DisposableBean {

    /** 图形验证码图片宽度（像素） */
    private static final int CAPTCHA_WIDTH = 130;

    /** 图形验证码图片高度（像素） */
    private static final int CAPTCHA_HEIGHT = 44;

    /** 验证码字符数量 */
    private static final int CAPTCHA_CODE_COUNT = 4;

    /** 干扰线条数量 */
    private static final int CAPTCHA_LINE_COUNT = 40;

    /** 默认验证码有效期（秒） */
    private static final long DEFAULT_EXPIRE_SECONDS = 120L;

    /** 默认过期缓存定时清理间隔（秒） */
    private static final long DEFAULT_PRUNE_INTERVAL_SECONDS = 60L;

    /** 限时内存缓存，键为 captchaKey，值为 4 位验证码原文 */
    private final TimedCache<String, String> captchaCache;

    /**
     * 构造方法：根据配置初始化限时验证码缓存并启动定时过期清理任务
     *
     * @param expireSeconds        验证码有效期（秒），对应 {@code blog.captcha.expire-seconds}
     * @param pruneIntervalSeconds 定时清理周期（秒），对应 {@code blog.captcha.prune-interval-seconds}
     */
    @Autowired
    public CaptchaServiceImpl(
            @Value("${blog.captcha.expire-seconds:120}") long expireSeconds,
            @Value("${blog.captcha.prune-interval-seconds:60}") long pruneIntervalSeconds) {
        long effectiveExpireSeconds = expireSeconds > 0 ? expireSeconds : DEFAULT_EXPIRE_SECONDS;
        long effectivePruneSeconds = pruneIntervalSeconds > 0 ? pruneIntervalSeconds : DEFAULT_PRUNE_INTERVAL_SECONDS;
        this.captchaCache = CacheUtil.newTimedCache(effectiveExpireSeconds * 1000L);
        this.captchaCache.schedulePrune(effectivePruneSeconds * 1000L);
    }

    /**
     * 生成 4 位干扰线图形验证码，将原文存入限时缓存并返回标准 Data URI Base64 图像
     *
     * @return 验证码响应对象（包含 {@code captchaKey} 与 {@code data:image/png;base64,...}）
     */
    @Override
    public CaptchaResponse generateCaptcha() {
        LineCaptcha lineCaptcha = CaptchaUtil.createLineCaptcha(
                CAPTCHA_WIDTH, CAPTCHA_HEIGHT, CAPTCHA_CODE_COUNT, CAPTCHA_LINE_COUNT);
        String captchaKey = UUID.randomUUID().toString().replace("-", "");
        String code = lineCaptcha.getCode();
        captchaCache.put(captchaKey, code);
        return new CaptchaResponse(captchaKey, lineCaptcha.getImageBase64Data());
    }

    /**
     * 校验并一次性消费验证码
     *
     * <p>通过 {@code get(key, false)} 读取缓存（不刷新最后访问时间，避免无限续期），
     * 读取后立即 {@code remove(key)} 删除缓存项，彻底防止验证码被重放攻击。</p>
     *
     * @param key  验证码唯一标识
     * @param code 用户输入的验证码文本
     * @return 匹配返回 {@code true}，否则返回 {@code false}
     */
    @Override
    public boolean verifyAndConsume(String key, String code) {
        if (key == null || key.isBlank()) {
            return false;
        }
        String normalizedKey = key.trim();
        String cachedCode;
        // 同步“不续期读取 + 立即移除”两步操作，避免并发请求重复消费同一验证码
        synchronized (captchaCache) {
            cachedCode = captchaCache.get(normalizedKey, false);
            captchaCache.remove(normalizedKey);
        }
        if (cachedCode == null || code == null || code.isBlank()) {
            return false;
        }
        return cachedCode.trim().equalsIgnoreCase(code.trim());
    }

    /**
     * 容器关闭时取消 {@link TimedCache} 的后台定时清理调度线程，释放系统资源
     */
    @Override
    public void destroy() {
        captchaCache.cancelPruneSchedule();
    }
}
