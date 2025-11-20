package com.crawler.infrastructure.ratelimit;

import java.util.concurrent.atomic.AtomicLong;

public class TokenBucket {
    private final long capacity;
    private final long refillRate;
    private final AtomicLong availableTokens;
    private final AtomicLong lastRefillTimestamp;

    public TokenBucket(long capacity, long refillRate) {
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.availableTokens = new AtomicLong(capacity);
        this.lastRefillTimestamp = new AtomicLong(System.currentTimeMillis());
    }

    public boolean tryConsume() {
        refill();

        long current = availableTokens.get();
        while (current > 0) {
            if (availableTokens.compareAndSet(current, current - 1)) {
                return true;
            }
            current = availableTokens.get();
        }
        return false;
    }

    private void refill() {
        long now = System.currentTimeMillis();
        long lastRefill = lastRefillTimestamp.get();
        long elapsedMs = now - lastRefill;

        if (elapsedMs > 0) {
            long tokensToAdd = (elapsedMs * refillRate) / 1000;

            if (tokensToAdd > 0) {
                long current = availableTokens.get();
                long newTokens = Math.min(capacity, current + tokensToAdd);

                if (availableTokens.compareAndSet(current, newTokens)) {
                    lastRefillTimestamp.compareAndSet(lastRefill, now);
                }
            }
        }
    }

    public long getAvailableTokens() {
        refill();
        return availableTokens.get();
    }

    public long getTimeUntilNextToken() {
        if (getAvailableTokens() > 0) {
            return 0;
        }
        return 1000 / refillRate;
    }
}