package com.crawler.infrastructure.ratelimit;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class RateLimiter {
    private final ConcurrentHashMap<String, TokenBucket> buckets;
    private final long capacity;
    private final long refillRate;
    private final ScheduledExecutorService cleanupExecutor;
    private final long cleanupIntervalMinutes;

    public RateLimiter(long capacity, long refillRate, long cleanupIntervalMinutes) {
        this.buckets = new ConcurrentHashMap<>();
        this.capacity = capacity;
        this.refillRate = refillRate;
        this.cleanupIntervalMinutes = cleanupIntervalMinutes;
        this.cleanupExecutor = Executors.newSingleThreadScheduledExecutor();

        startCleanupTask();
    }

    public boolean allowRequest(String clientId) {
        TokenBucket bucket = buckets.computeIfAbsent(clientId,
                k -> new TokenBucket(capacity, refillRate));
        return bucket.tryConsume();
    }

    public long getRetryAfterMs(String clientId) {
        TokenBucket bucket = buckets.get(clientId);
        if (bucket == null) {
            return 0;
        }
        return bucket.getTimeUntilNextToken();
    }

    public long getAvailableTokens(String clientId) {
        TokenBucket bucket = buckets.get(clientId);
        if (bucket == null) {
            return capacity;
        }
        return bucket.getAvailableTokens();
    }

    public long getCapacity() {
        return capacity;
    }

    public void removeClient(String clientId) {
        buckets.remove(clientId);
    }

    private void startCleanupTask() {
        cleanupExecutor.scheduleAtFixedRate(() -> {
            buckets.entrySet().removeIf(entry ->
                    entry.getValue().getAvailableTokens() >= capacity
            );
        }, cleanupIntervalMinutes, cleanupIntervalMinutes, TimeUnit.MINUTES);
    }

    public void shutdown() {
        cleanupExecutor.shutdown();
        try {
            if (!cleanupExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                cleanupExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            cleanupExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    public int getTrackedClientsCount() {
        return buckets.size();
    }
}