package org.xu.ailearn.limiter;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * @author xucanjin
 * @date 2026/12/09
 * 固定窗口计数器限流
 */
public class FixedWindowRateLimiter {

    private final int maxRequests;      // 窗口内最大请求数
    private final long windowMillis;    // 窗口大小（毫秒）

    private volatile long windowStart;  // 当前窗口起始时间
    private final AtomicInteger counter = new AtomicInteger(0);

    public FixedWindowRateLimiter(int maxRequests, long windowMillis) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
        this.windowStart = System.currentTimeMillis();
    }

    public synchronized boolean tryAcquire() {
        long now = System.currentTimeMillis();
        if (now - windowStart >= windowMillis) {
            windowStart = now;
            counter.set(0);
        }
        return counter.incrementAndGet() <= maxRequests;
    }


    public static void main(String[] args) throws InterruptedException {
        FixedWindowRateLimiter limiter = new FixedWindowRateLimiter(5, 1000);

        for (int i = 1; i <= 10; i++) {
            boolean allowed = limiter.tryAcquire();
            System.out.printf("请求 %d: %s%n", i, allowed ? "通过" : "拒绝");
            Thread.sleep(100);  // 模拟 100ms 一个请求
        }
    }
}
