package org.xu.ailearn.limiter;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.atomic.AtomicReference;

/**
 * @author xucanjin
 * @date 2026/12/10
 * 无锁令牌桶（使用 CAS 替代 synchronized）
 */
@Slf4j
public class LockFreeTokenBucket {
    // 桶容量
    private final long maxTokens;
    private final double refillRate;

    // 把 availableTokens 和 lastRefillTime 打包成一个不可变对象
    private static class State {
        // 可用令牌数
        final double availableTokens;
        // 上次补充令牌的时间
        final long timestamp;
        State(double tokens, long timestamp) {
            this.availableTokens = tokens;
            this.timestamp = timestamp;
        }
    }

    /**
     * 把"多字段原子更新"转化为"单引用原子替换"
     */
    private final AtomicReference<State> state;

    public LockFreeTokenBucket(long maxTokens, double refillPerSec) {
        this.maxTokens = maxTokens;
        this.refillRate = refillPerSec / 1000.0;
        this.state = new AtomicReference<>(new State(maxTokens, System.currentTimeMillis()));
    }

    public boolean tryAcquire(int tokens) {
        while (true) {
            State current = state.get();
            long now = System.currentTimeMillis();
            // 计算时间差值
            long elapsed = now - current.timestamp;

            // 计算补充后的令牌数
            double refilled = Math.min(maxTokens, current.availableTokens + elapsed * refillRate);
            log.info("可用令牌数:{}", refilled);
            // 可用令牌数小于需要的令牌
            if (refilled < tokens) {
                return false;  // 不够，直接返回
            }

            // CAS更新
            State next = new State(refilled - tokens, now);
            if (state.compareAndSet(current, next)) {
                return true;
            }
            // CAS失败,重试
        }
    }


    public static void main(String[] args) throws Exception {
        // 桶容量 10，每秒补充 5 个令牌
        LockFreeTokenBucket limiter = new LockFreeTokenBucket(10, 5);

        System.out.println("=== 突发流量（连续发 15 个请求）===");
        for (int i = 1; i <= 15; i++) {
            boolean allowed = limiter.tryAcquire(1);
            log.info("请求 {}: {}", i, allowed ? "通过" : "拒绝");
        }

        System.out.println("\n=== 等待 2 秒后（令牌恢复）===");
        Thread.sleep(2000);
        for (int i = 16; i <= 22; i++) {
            boolean allowed = limiter.tryAcquire(1);
            System.out.printf("请求 %d: %s%n", i, allowed ? "通过" : "拒绝");
        }

    }

}
