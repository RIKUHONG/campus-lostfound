package com.lostfound.project.common;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 按调用方每分钟计数的内存限流器（固定窗口）
 * key 形如 "vision:1001"，chat / match 等其他 AI 能力后续复用
 */
@Component
public class MinuteRateLimiter {

    private static final int CLEAN_THRESHOLD = 5000;

    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    /**
     * 尝试获取一次配额
     *
     * @param key             限流键（能力:用户ID）
     * @param limitPerMinute  每分钟允许的最大次数
     * @return true-允许调用；false-超出本分钟配额
     */
    public boolean allow(String key, int limitPerMinute) {
        long bucket = System.currentTimeMillis() / 60_000;
        Window window = windows.compute(key, (k, old) -> {
            if (old == null || old.bucket != bucket) {
                return new Window(bucket);
            }
            old.count.incrementAndGet();
            return old;
        });
        if (windows.size() > CLEAN_THRESHOLD) {
            windows.entrySet().removeIf(e -> e.getValue().bucket != bucket);
        }
        return window.count.get() <= limitPerMinute;
    }

    private static final class Window {
        private final long bucket;
        private final AtomicInteger count = new AtomicInteger(1);

        private Window(long bucket) {
            this.bucket = bucket;
        }
    }
}
