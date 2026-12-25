package com.bit.springblogdemo.common.utils;

import com.bit.springblogdemo.common.exception.BlogException;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * AI 接口按用户自然日配额限流器（内存轻量实现）
 */
@Component
public class AiRateLimiter {

    private final ConcurrentHashMap<String, AtomicInteger> dailyCounter = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Long> lastRequestAt = new ConcurrentHashMap<>();

    /**
     * 消费 1 次额度，返回消费后的剩余次数；超额或过于频繁时抛出业务异常
     */
    public int consume(Integer userId, int dailyLimit) {
        if (userId == null) {
            throw new BlogException("请先登录再使用 AI 写作助手");
        }
        int effectiveLimit = Math.max(1, dailyLimit);

        // 防连点：同一用户 1.2 秒内不允许重复发起请求
        long now = System.currentTimeMillis();
        Long prev = lastRequestAt.put(userId, now);
        if (prev != null && now - prev < 1200L) {
            throw new BlogException("AI 请求过于频繁，请稍候片刻再试");
        }

        String today = LocalDate.now().toString();
        cleanupOldDates(today);

        String key = today + ":" + userId;
        AtomicInteger counter = dailyCounter.computeIfAbsent(key, k -> new AtomicInteger(0));
        int used = counter.incrementAndGet();
        if (used > effectiveLimit) {
            counter.decrementAndGet();
            throw new BlogException("今日 AI 写作助手额度已用完（上限 " + effectiveLimit + " 次/日），请明日再试");
        }
        return Math.max(0, effectiveLimit - used);
    }

    /**
     * 查询用户今日剩余可用次数
     */
    public int remaining(Integer userId, int dailyLimit) {
        int effectiveLimit = Math.max(1, dailyLimit);
        if (userId == null) {
            return effectiveLimit;
        }
        String key = LocalDate.now() + ":" + userId;
        AtomicInteger counter = dailyCounter.get(key);
        int used = counter == null ? 0 : counter.get();
        return Math.max(0, effectiveLimit - used);
    }

    /**
     * 清空限流状态（主要用于测试重置）
     */
    public void clear() {
        dailyCounter.clear();
        lastRequestAt.clear();
    }

    private void cleanupOldDates(String today) {
        if (dailyCounter.size() > 2000) {
            dailyCounter.keySet().removeIf(k -> !k.startsWith(today + ":"));
        }
    }
}
