package com.crawler;

import com.crawler.adapters.web.CrawlController;
import com.crawler.adapters.web.RateLimitFilter;
import com.crawler.application.usecase.GetCrawl;
import com.crawler.application.usecase.StartCrawl;
import com.crawler.application.port.out.CrawlRepository;
import com.crawler.application.port.out.CrawlEngine;
import com.crawler.config.Config;

import com.crawler.infrastructure.persistence.InMemoryCrawlRepository;
import com.crawler.infrastructure.cache.CrawlViewCache;
import com.crawler.infrastructure.execution.CrawlWorker;
import com.crawler.infrastructure.execution.ExecutorCrawlEngine;
import com.crawler.infrastructure.ratelimit.RateLimiter;
import com.google.gson.Gson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static spark.Spark.*;

public class Main {

    public static void main(String[] args) {

        Logger LOG = LoggerFactory.getLogger(CrawlWorker.class);

        int crawlThreads = Config.getInt("CRAWL_THREAD_POOL");
        int fetchThreads = Config.getInt("FETCH_THREAD_POOL");
        int maxConcurrent = Config.getInt("MAX_CONCURRENT_CRAWLS");
        long minIntervalMs = Config.getLong("CRAWL_SNAPSHOT_INTERVAL_MS");
        int maxUrlsPerView = Config.getInt("CRAWL_SNAPSHOT_URL_LIMIT");
        String baseUrl = Config.get("BASE_URL");

        CrawlRepository registry = new InMemoryCrawlRepository();
        CrawlViewCache viewCache = new CrawlViewCache(minIntervalMs, maxUrlsPerView);
        Gson gson = new Gson();
        CrawlWorker worker = new CrawlWorker();
        CrawlEngine runner = new ExecutorCrawlEngine(crawlThreads, fetchThreads, maxConcurrent, worker, viewCache);

        StartCrawl startCrawl = new StartCrawl(registry, runner, baseUrl);
        GetCrawl getCrawl = new GetCrawl(registry);

        RateLimiter rateLimiter = new RateLimiter(100, 10, 60);

        port(Config.getInt("APP_PORT"));

        CrawlController controller = new CrawlController(startCrawl, getCrawl, viewCache, gson);
        RateLimitFilter rateLimitFilter = new RateLimitFilter(rateLimiter, true);
        rateLimitFilter.register();

        controller.registerRoutes();

        init();

        LOG.debug("Crawler API running on http://localhost:{}", port());
    }
}
