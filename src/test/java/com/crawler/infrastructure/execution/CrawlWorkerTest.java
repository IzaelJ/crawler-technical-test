package com.crawler.infrastructure.execution;

import com.crawler.domain.entity.CrawlRecord;
import com.crawler.domain.entity.CrawlStatus;
import com.crawler.infrastructure.cache.CrawlViewCache;
import org.junit.jupiter.api.*;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.concurrent.*;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;

class CrawlWorkerTest {

    private HttpServer server;
    private int port;
    private ExecutorService fetchPool;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        port = server.getAddress().getPort();

        server.createContext("/index", html("<a href=\"/a.html\">A</a>\n"
                + "<a href=\"/a.html\">A-dup</a>\n"
                + "<a href=\"/b.html\">B</a>\n"));
        server.createContext("/a.html", html("<html><body>very secure SECURITY topic here</body></html>"));
        server.createContext("/b.html", html("<html><body>just a page</body></html>"));
        server.setExecutor(Executors.newFixedThreadPool(2));
        server.start();

        fetchPool = Executors.newFixedThreadPool(2);
    }

    @AfterEach
    void tearDown() {
        if (server != null) server.stop(0);
        if (fetchPool != null) {
            fetchPool.shutdownNow();
            try { fetchPool.awaitTermination(3, TimeUnit.SECONDS); } catch (InterruptedException ignored) {}
        }
    }

    private static HttpHandler html(String body) {
        return exchange -> respond(exchange, 200, "text/html; charset=utf-8",
                body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static void respond(HttpExchange ex, int code, String contentType, byte[] bytes) throws IOException {
        ex.getResponseHeaders().add("Content-Type", contentType);
        ex.sendResponseHeaders(code, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String base() {
        return "http://127.0.0.1:" + port + "/";
    }

    @Test
    void shouldVisitUniqueLinksAndFindKeyword_whenSiteContainsDuplicates() {
        CrawlWorker worker = new CrawlWorker();
        CrawlViewCache cache = mock(CrawlViewCache.class);

        CrawlRecord rec = new CrawlRecord("t1", "security", base(), Instant.now(), CrawlStatus.PENDING);
        rec.frontier.add(base() + "index");

        CrawlWorker.Result result = worker.run(rec, fetchPool, cache);

        assertThat(result, is(CrawlWorker.Result.SUCCESS));
        assertThat(rec.visited, hasItems(base() + "index", base() + "a.html", base() + "b.html"));
        assertThat(rec.visited.size(), is(4));

        assertThat(rec.seen.size(), greaterThanOrEqualTo(2));
        assertThat(rec.urlsFound, hasItem(base() + "a.html"));

        verify(cache, atLeastOnce()).maybeUpdate(rec);
    }

    @Test
    void shouldSucceedEvenWhenCacheThrowsException_whenCrawlingPages() {
        CrawlWorker worker = new CrawlWorker();
        CrawlViewCache cache = mock(CrawlViewCache.class);
        doThrow(new RuntimeException("cache-broken")).when(cache).maybeUpdate(any());

        CrawlRecord rec = new CrawlRecord("t2", "security", base(), Instant.now(), CrawlStatus.PENDING);
        rec.frontier.add(base() + "index");

        CrawlWorker.Result result = worker.run(rec, fetchPool, cache);

        assertThat(result, is(CrawlWorker.Result.SUCCESS));
        assertThat(rec.visited.size(), greaterThanOrEqualTo(1));
    }

    @Test
    void shouldReturnCancelled_whenThreadIsInterruptedBeforeRun() {
        CrawlWorker worker = new CrawlWorker();
        CrawlViewCache cache = mock(CrawlViewCache.class);

        CrawlRecord rec = new CrawlRecord("t3", "security", base(), Instant.now(), CrawlStatus.PENDING);
        rec.frontier.add(base() + "index");

        Thread.currentThread().interrupt();
        try {
            CrawlWorker.Result result = worker.run(rec, fetchPool, cache);
            assertThat(result, is(CrawlWorker.Result.CANCELLED));
        } finally {
            Thread.interrupted();
        }
    }
}