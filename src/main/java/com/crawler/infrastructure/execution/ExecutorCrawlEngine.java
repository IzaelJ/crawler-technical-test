package com.crawler.infrastructure.execution;

import com.crawler.application.port.out.CrawlEngine;
import com.crawler.domain.entity.CrawlRecord;
import com.crawler.domain.entity.CrawlStatus;
import com.crawler.infrastructure.cache.CrawlViewCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class ExecutorCrawlEngine implements CrawlEngine, AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(ExecutorCrawlEngine.class);

    private final ExecutorService crawlPool;
    private final ExecutorService fetchPool;
    private final Semaphore runSlots;
    private final CrawlWorker worker;
    private final CrawlViewCache viewCache;

    public ExecutorCrawlEngine(int crawlThreads, int fetchThreads, int maxConcurrent, CrawlWorker worker, CrawlViewCache viewCache) {
        this.crawlPool = fixed("crawl", crawlThreads);
        this.fetchPool = fixed("fetch", fetchThreads);
        this.runSlots = new Semaphore(maxConcurrent);
        this.worker = worker;
        this.viewCache = viewCache;
    }

    @Override
    public void run(CrawlRecord record) {
        crawlPool.submit(() -> {
            boolean acquired = false;
            try {
                runSlots.acquire();
                acquired = true;

                LOG.info("Crawl {} starting (baseUrl={}, keyword={})", record.id, record.baseUrl, record.keyword);
                record.status = CrawlStatus.ACTIVE;
                safeUpdateView(record);

                CrawlWorker.Result result = worker.run(record, fetchPool, viewCache);

                switch (result) {
                    case SUCCESS:
                        record.status = CrawlStatus.DONE;
                        LOG.info("Crawl {} finished", record.id);
                        break;
                    case CANCELLED:
                        record.status = CrawlStatus.CANCELLED;
                        LOG.warn("Crawl {} cancelled", record.id);
                        break;
                    case FAILED:
                    default:
                        record.status = CrawlStatus.FAILED;
                        LOG.error("Crawl {} failed", record.id);
                        break;
                }

            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                record.status = CrawlStatus.CANCELLED;
                LOG.warn("Crawl {} cancelled while waiting for slot", record.id);

            } catch (Exception ex) {
                record.status = CrawlStatus.FAILED;
                LOG.error("Crawl {} unexpected failure: {}", record.id, ex.getMessage(), ex);

            } finally {
                record.finishedAt = Instant.now();
                safeUpdateView(record);
                if (acquired) runSlots.release();
            }
        });
    }

    private void safeUpdateView(CrawlRecord record) {
        try {
            viewCache.updateNow(record);
        } catch (Exception e) {
            LOG.warn("View cache update failed for {}: {}", record.id, e.getMessage());
        }
    }

    private static ExecutorService fixed(String prefix, int n) {
        AtomicInteger c = new AtomicInteger(1);
        ThreadFactory tf = r -> {
            Thread t = new Thread(r);
            t.setName(prefix + "-" + c.getAndIncrement());
            t.setDaemon(true);
            return t;
        };
        return new ThreadPoolExecutor(n, n, 0L, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>(), tf);
    }

    @Override
    public void close() {
        shutdownGracefully(crawlPool, "crawlPool");
        shutdownGracefully(fetchPool, "fetchPool");
    }

    private void shutdownGracefully(ExecutorService svc, String name) {
        svc.shutdown();
        try {
            if (!svc.awaitTermination(10, TimeUnit.SECONDS)) {
                LOG.warn("{} still busy; forcing shutdownNow()", name);
                svc.shutdownNow();
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            svc.shutdownNow();
        }
    }
}