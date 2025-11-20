package com.crawler.infrastructure.cache;


import com.crawler.adapters.dto.CrawlView;
import com.crawler.adapters.web.mappers.CrawlDtoMapper;
import com.crawler.domain.entity.CrawlRecord;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public class CrawlViewCache {
    private final ConcurrentHashMap<String, CrawlView> cache = new ConcurrentHashMap<>();

    private final ConcurrentHashMap<String, AtomicLong> lastUpdate = new ConcurrentHashMap<>();

    private final long minIntervalMs;
    private final int maxUrlsPerView;

    public CrawlViewCache(long minIntervalMs, int maxUrlsPerView) {
        this.minIntervalMs = Math.max(0, minIntervalMs);
        this.maxUrlsPerView = maxUrlsPerView;
    }

    public void maybeUpdate(CrawlRecord record) {
        long now = System.currentTimeMillis();
        var stamp = lastUpdate.computeIfAbsent(record.id, k -> new AtomicLong(0));
        long prev = stamp.get();
        if (now - prev >= minIntervalMs && stamp.compareAndSet(prev, now)) {
            cache.put(record.id, CrawlDtoMapper.toView(record, maxUrlsPerView));
        }
    }

    public void updateNow(CrawlRecord record) {
        cache.put(record.id, CrawlDtoMapper.toView(record, maxUrlsPerView));
        lastUpdate.computeIfAbsent(record.id, k -> new AtomicLong()).set(System.currentTimeMillis());
    }

    public CrawlView get(String id) {
        return cache.get(id);
    }
}
