package com.crawler.adapters.web.mappers;

import com.crawler.adapters.dto.CrawlView;
import com.crawler.domain.entity.CrawlRecord;
import com.crawler.domain.entity.CrawlStatus;

import java.util.stream.Collectors;

public class CrawlDtoMapper {

    private CrawlDtoMapper() {
    }

    public static CrawlView toView(CrawlRecord record, int maxUrls) {
        CrawlView view = new CrawlView();
        view.id = record.id;
        view.status = record.status == null ? CrawlStatus.PENDING : record.status;
        view.urls = record.urlsFound.stream().limit(Math.max(0, maxUrls)).collect(Collectors.toList());

        return view;
    }
}
