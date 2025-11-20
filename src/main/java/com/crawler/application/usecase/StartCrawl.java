package com.crawler.application.usecase;


import com.crawler.application.port.out.CrawlRepository;
import com.crawler.application.port.out.CrawlEngine;
import com.crawler.domain.entity.CrawlRecord;
import com.crawler.domain.entity.CrawlStatus;
import com.crawler.application.shared.IdGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.MalformedURLException;
import java.net.URL;
import java.time.Instant;

public class StartCrawl {

    private static final Logger LOG = LoggerFactory.getLogger(StartCrawl.class);

    private final CrawlRepository registry;
    private final CrawlEngine runner;
    private final String baseUrl;

    public StartCrawl(CrawlRepository registry, CrawlEngine runner, String baseUrl) {
        this.registry = registry;
        this.runner = runner;
        this.baseUrl = baseUrl;
    }

    public String execute(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("Keyword must be provided");
        }

        try {
            new URL(baseUrl);
        } catch (MalformedURLException e) {
            throw new IllegalStateException("BASE_URL is not valid: " + baseUrl, e);
        }

        String id = IdGenerator.next8();

        CrawlRecord record = new CrawlRecord(id, keyword, baseUrl, Instant.now(), CrawlStatus.PENDING);

        registry.save(record);
        runner.run(record);

        LOG.debug("Crawl {} submitted", id);
        return id;
    }
}