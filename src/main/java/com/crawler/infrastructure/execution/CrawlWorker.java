package com.crawler.infrastructure.execution;

import com.crawler.config.Config;
import com.crawler.domain.entity.CrawlRecord;
import com.crawler.infrastructure.cache.CrawlViewCache;
import com.crawler.infrastructure.http.HttpFetcher;
import com.crawler.infrastructure.parsing.HtmlText;
import com.crawler.infrastructure.parsing.LinkExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;

public class CrawlWorker {
    private static final Logger LOG = LoggerFactory.getLogger(CrawlWorker.class);

    public enum Result {SUCCESS, FAILED, CANCELLED}

    private static final int crawlMaxPages = Config.getInt("CRAWL_MAX_PAGES");
    private static final int crawlMaxDiscovered = Config.getInt("CRAWL_MAX_DISCOVERED");
    ;
    private static final long crawlPoliteDelayMs = Config.getLong("CRAWL_POLITE_DELAY_MS");
    ;
    private static final long crawlPoliteDelayNs = TimeUnit.MILLISECONDS.toNanos(crawlPoliteDelayMs);

    private final AtomicLong nextSlotNs = new AtomicLong();

    public Result run(CrawlRecord record, ExecutorService fetchPool, CrawlViewCache cache) {

        final String lowerCaseKeyword = record.keyword.toLowerCase(Locale.ROOT);

        try {
            int parallel;
            try {
                parallel = Math.max(1, ((ThreadPoolExecutor) fetchPool).getMaximumPoolSize());
            } catch (ClassCastException e) {
                parallel = 8;
            }

            while (!record.frontier.isEmpty() && record.visited.size() < crawlMaxPages) {
                if (Thread.currentThread().isInterrupted()) {
                    LOG.info("Crawl {} interrupted; cancelling.", record.id);
                    return Result.CANCELLED;
                }

                final List<String> batch = new ArrayList<>(parallel);
                for (int i = 0; i < parallel && !record.frontier.isEmpty(); i++) {
                    String next = record.frontier.poll();
                    if (next == null) break;
                    if (record.visited.add(next)) {
                        batch.add(next);
                    }
                }
                if (batch.isEmpty()) break;

                CompletableFuture<?>[] tasks = batch.stream().map(url -> CompletableFuture.runAsync(() -> {
                    try {
                        processUrl(record, url, lowerCaseKeyword);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    } catch (Exception e) {
                        LOG.warn("Unhandled error processing {}: {}", url, e.getMessage(), e);
                    }
                }, fetchPool).whenComplete((v, ex) -> {
                    if (ex != null) {
                        LOG.warn("Async execution exception for {}: {}", url, ex.getMessage(), ex);
                    }
                })).toArray(CompletableFuture[]::new);

                CompletableFuture.allOf(tasks).join();

                try {
                    cache.maybeUpdate(record);
                } catch (Exception cacheEx) {
                    LOG.warn("Cache update failed for crawl {}: {}", record.id, cacheEx.getMessage());
                }
            }

            return Result.SUCCESS;

        } catch (Exception e) {
            LOG.error("Unexpected worker failure for {}: {}", record.id, e.getMessage(), e);
            return Result.FAILED;
        }
    }

    private void processUrl(CrawlRecord record, String url, String kwLower) throws InterruptedException {
        awaitPoliteSlot();

        try {
            String html = HttpFetcher.fetchAsync(url).join();
            if (html == null) return;

            if (kwLower != null) {
                String text = HtmlText.extractVisibleText(html);
                if (text.toLowerCase(Locale.ROOT).contains(kwLower)) {
                    record.urlsFound.add(url);
                }
            }

            var links = LinkExtractor.extractSameOriginLinks(record.baseUrl, html);
            for (String link : links) {
                if (record.seen.size() >= crawlMaxDiscovered) break;
                if (record.seen.add(link) && !record.visited.contains(link)) {
                    record.frontier.add(link);
                }
            }

        } catch (CompletionException ce) {
            if (ce.getCause() instanceof InterruptedException) {
                Thread.currentThread().interrupt();
                throw (InterruptedException) ce.getCause();
            }
            LOG.warn("Error fetching {}: {}", url, ce.getCause() == null ? ce.getMessage() : ce.getCause().getMessage());
        } catch (Exception e) {
            LOG.warn("Error fetching {}: {}", url, e.getMessage());
        }
    }

    private void awaitPoliteSlot() {
        for (; ; ) {
            long now = System.nanoTime();
            long slot = nextSlotNs.get();
            long due = Math.max(now, slot);
            if (nextSlotNs.compareAndSet(slot, due + crawlPoliteDelayNs)) {
                long wait = due - now;
                if (wait > 0) LockSupport.parkNanos(wait);
                return;
            }
        }
    }
}