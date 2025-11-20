package com.crawler.domain.entity;

import java.time.Instant;
import java.util.*;

public class CrawlRecord {
    public final String id;
    public final String keyword;
    public final String baseUrl;
    public final Queue<String> frontier = new java.util.concurrent.ConcurrentLinkedQueue<>();
    public final Set<String> visited   = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public final Set<String> seen   = java.util.concurrent.ConcurrentHashMap.newKeySet();
    public final java.util.Set<String> urlsFound = java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());
    public volatile CrawlStatus status;
    public volatile Instant startedAt;
    public volatile Instant finishedAt = null;

    public CrawlRecord(String id, String keyword, String baseUrl, Instant startedAt, CrawlStatus status) {
        this.id = id;
        this.keyword = keyword.toLowerCase();
        this.baseUrl = baseUrl;
        this.startedAt = startedAt;
        this.status = status;
        frontier.add(baseUrl);
    }

}
