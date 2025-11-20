package com.crawler.application.port.out;

import com.crawler.domain.entity.CrawlRecord;

public interface CrawlEngine {
    void run(CrawlRecord record);
}