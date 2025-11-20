package com.crawler.adapters.dto;

import com.crawler.domain.entity.CrawlStatus;

import java.util.List;

public final class CrawlView {
    public String id;
    public CrawlStatus status;
    public List<String> urls;

    public CrawlView() {
    }
}