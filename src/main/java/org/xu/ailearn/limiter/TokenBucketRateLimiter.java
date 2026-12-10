package org.xu.ailearn.limiter;

import java.util.concurrent.atomic.AtomicLong;

/**
 * @author xucanjin
 * @date 2026/12/09
 * 令牌桶限流
 * - 以固定速率向桶中添加令牌
 * - 请求到来时消耗一个令牌
 */
public class TokenBucketRateLimiter {
    // 桶容量
    private final long maxTokens;
    // 每毫秒补充的令牌数
    private final double refillRate;
    // 上次补充令牌的时间
    private final AtomicLong lastRefillTime;
    // 当前可用令牌数
    private double availableTokens;

    /**
     * @param maxTokens    桶容量（最大突发量）
     * @param refillPerSec 每秒补充的令牌数（稳态速率）
     */
    public TokenBucketRateLimiter(long maxTokens, double refillPerSec) {
        this.maxTokens = maxTokens;
        this.refillRate = refillPerSec / 1000.0;
        this.lastRefillTime = new AtomicLong(System.currentTimeMillis());
        this.availableTokens = maxTokens;
    }

    public synchronized boolean tryAcquire(int tokens) {
        refill();
        // 判断够不够, 够了就扣减
        if (availableTokens >= tokens) {
            availableTokens -= tokens;
            return true;
        }
        return false;
    }

    public boolean tryAcquire() {
        return tryAcquire(1);
    }

    /**
     * 阻塞等待直到获取令牌（带超时）
     */
    public synchronized boolean acquire(int tokens, long timeoutMillis) throws InterruptedException {
        long deadline = System.currentTimeMillis() + timeoutMillis;

        while (true) {
            refill();
            if (availableTokens >= tokens) {
                availableTokens -= tokens;
                return true;
            }

            long waitTime = deadline - System.currentTimeMillis();
            if (waitTime <= 0) {
                return false;
            }

            // 计算需要等待多久才能攒够令牌
            long needTokens = (long) Math.ceil(tokens - availableTokens);
            long refillWait = (long) Math.ceil(needTokens / refillRate);
            Thread.sleep(Math.min(waitTime, Math.max(refillWait, 1)));
        }
    }

    /**
     * 令牌补充逻辑
     */
    private void refill() {
        long now = System.currentTimeMillis();
        // 计算距离上次补充过了多久
        long elapsed = now - lastRefillTime.get();
        if (elapsed > 0) {
            // 新增令牌
            double newTokens = elapsed * refillRate;
            // 桶容量上限控制
            availableTokens = Math.min(maxTokens, availableTokens + newTokens);
            lastRefillTime.set(now);
        }
    }
}
