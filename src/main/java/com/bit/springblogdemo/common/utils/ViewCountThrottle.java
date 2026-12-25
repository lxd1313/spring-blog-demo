package com.bit.springblogdemo.common.utils;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 文章阅读量防刷节流器（单机内存滑动窗口）
 *
 * <p>同一访问者（登录用户 ID 或游客 IP）在冷却窗口内重复刷新同一篇文章详情不重复累加阅读量。</p>
 */
@Component
public class ViewCountThrottle {

    /**
     * 同一访客对同一篇文章的去重窗口：5 分钟
     */
    private static final long WINDOW_MS = 5 * 60 * 1000L;

    /**
     * 最大记录容量上限，防止极端情况内存增长
     */
    private static final int MAX_ENTRIES = 10_000;

    private final ConcurrentHashMap<String, Long> seenMap = new ConcurrentHashMap<>();

    /**
     * 判断本次访问是否应当累加阅读量；若允许则写入冷却记录
     */
    public boolean shouldIncrement(String viewerKey, Integer blogId) {
        if (blogId == null) {
            return false;
        }
        String safeViewer = (viewerKey == null || viewerKey.isBlank()) ? "anonymous" : viewerKey.trim();
        long now = System.currentTimeMillis();
        if (seenMap.size() >= MAX_ENTRIES) {
            seenMap.entrySet().removeIf(entry -> entry.getValue() <= now);
            if (seenMap.size() >= MAX_ENTRIES) {
                seenMap.clear();
            }
        }

        String compositeKey = safeViewer + ":" + blogId;
        Long expireAt = seenMap.get(compositeKey);
        if (expireAt != null && expireAt > now) {
            return false;
        }
        seenMap.put(compositeKey, now + WINDOW_MS);
        return true;
    }

    /**
     * 清空节流记录（主要用于测试重置）
     */
    public void clear() {
        seenMap.clear();
    }
}
