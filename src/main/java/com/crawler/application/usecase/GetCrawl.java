package com.crawler.application.usecase;


import com.crawler.application.port.out.CrawlRepository;
import com.crawler.domain.entity.CrawlRecord;

import java.util.Optional;

public class GetCrawl {

    private final CrawlRepository registry;

    public GetCrawl(CrawlRepository registry) {
        this.registry = registry;
    }

    public Optional<CrawlRecord> execute(String id) {
        return registry.findById(id);
    }
}