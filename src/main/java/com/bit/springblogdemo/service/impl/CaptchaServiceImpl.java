package com.bit.springblogdemo.service.impl;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import cn.hutool.captcha.generator.RandomGenerator;
import com.bit.springblogdemo.common.constant.Constant;
import com.bit.springblogdemo.common.exception.BlogException;
import com.bit.springblogdemo.pojo.response.CaptchaResponse;
import com.bit.springblogdemo.service.CaptchaService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.awt.Color;
import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基于 Hutool 的图形验证码服务实现
 */
@Service
public class CaptchaServiceImpl implements CaptchaService {

    /**
     * 宣纸底色，与前端登录/注册页卡片视觉保持一致
     */
    private static final Color PAPER_BACKGROUND = new Color(247, 244, 238);

    private final ConcurrentHashMap<String, CaptchaEntry> store = new ConcurrentHashMap<>();

    @Override
    public CaptchaResponse generateCaptcha() {
        long now = System.currentTimeMillis();
        evictExpiredOrOverflow(now);

        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(
                128,
                42,
                new RandomGenerator(Constant.CAPTCHA_CHARS, 4),
                24
        );
        captcha.setBackground(PAPER_BACKGROUND);
        captcha.createCode();

        String captchaKey = UUID.randomUUID().toString().replace("-", "");
        String normalizedCode = captcha.getCode().toLowerCase(Locale.ROOT);
        store.put(captchaKey, new CaptchaEntry(normalizedCode, now + Constant.CAPTCHA_EXPIRE_MS));

        return new CaptchaResponse(captchaKey, captcha.getImageBase64Data());
    }

    @Override
    public void verifyAndConsume(String captchaKey, String captchaCode) {
        if (!StringUtils.hasText(captchaKey) || !StringUtils.hasText(captchaCode)) {
            throw new BlogException("请输入验证码");
        }

        CaptchaEntry entry = store.remove(captchaKey.trim());
        if (entry == null || System.currentTimeMillis() > entry.expireAt()) {
            throw new BlogException("验证码已过期，请刷新后重试");
        }

        String normalizedInput = captchaCode.trim().toLowerCase(Locale.ROOT);
        if (!entry.code().equals(normalizedInput)) {
            throw new BlogException("验证码错误");
        }
    }

    private void evictExpiredOrOverflow(long now) {
        store.entrySet().removeIf(item -> item.getValue().expireAt() <= now);
        if (store.size() >= Constant.CAPTCHA_MAX_SIZE) {
            store.entrySet().stream()
                    .min(Comparator.comparingLong(e -> e.getValue().expireAt()))
                    .map(Map.Entry::getKey)
                    .ifPresent(store::remove);
            if (store.size() >= Constant.CAPTCHA_MAX_SIZE) {
                store.clear();
            }
        }
    }

    private record CaptchaEntry(String code, long expireAt) {
    }
}
