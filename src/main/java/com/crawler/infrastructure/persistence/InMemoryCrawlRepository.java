package com.crawler.infrastructure.persistence;

import com.crawler.application.port.out.CrawlRepository;
import com.crawler.domain.entity.CrawlRecord;

import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public class InMemoryCrawlRepository implements CrawlRepository {

    private final ConcurrentMap<String, CrawlRecord> map = new ConcurrentHashMap<>();

    @Override
    public void save(CrawlRecord record) {
        map.put(record.id, record);
    }

    @Override
    public Optional<CrawlRecord> findById(String id) {
        return Optional.ofNullable(map.get(id));
    }
}
