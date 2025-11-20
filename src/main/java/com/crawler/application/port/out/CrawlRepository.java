package com.crawler.application.port.out;

import com.crawler.domain.entity.CrawlRecord;

import java.util.Optional;

public interface CrawlRepository {
    void save(CrawlRecord record);

    Optional<CrawlRecord> findById(String id);

}