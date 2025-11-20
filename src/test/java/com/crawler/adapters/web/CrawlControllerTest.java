package com.crawler.adapters.web;

import com.crawler.adapters.dto.CrawlView;
import com.crawler.application.usecase.GetCrawl;
import com.crawler.application.usecase.StartCrawl;
import com.crawler.domain.entity.CrawlRecord;
import com.crawler.domain.entity.CrawlStatus;
import com.crawler.infrastructure.cache.CrawlViewCache;
import com.google.gson.Gson;
import org.junit.jupiter.api.*;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.ServerSocket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static spark.Spark.*;

class CrawlControllerTest {

    private static final Gson gson = new Gson();
    private StartCrawl startCrawl;
    private GetCrawl getCrawl;
    private CrawlViewCache cache;
    private String baseUrl;

    @BeforeEach
    void setup() throws IOException {
        int port = randomFreePort();
        port(port);

        startCrawl = mock(StartCrawl.class);
        getCrawl = mock(GetCrawl.class);
        cache = mock(CrawlViewCache.class);

        new CrawlController(startCrawl, getCrawl, cache, gson).registerRoutes();
        awaitInitialization();
        baseUrl = "http://localhost:" + port;
    }

    @AfterEach
    void teardown() {
        stop();
        awaitStop();
    }

    @Test
    void shouldReturn201AndId_whenPostValidKeyword() throws Exception {
        when(startCrawl.execute("security")).thenReturn("abc123");

        HttpResponse resp = postJson(baseUrl + "/crawl",
                gson.toJson(Map.of("keyword", "security")));

        assertThat(resp.status, is(201));
        assertThat(resp.body, is(notNullValue()));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json, hasKey("id"));
        assertThat(json.get("id"), is("abc123"));

        verify(startCrawl, times(1)).execute("security");
        verifyNoMoreInteractions(startCrawl);
        verifyNoInteractions(getCrawl, cache);
    }

    @Test
    void shouldReturn400_whenKeywordTooShort() throws Exception {
        HttpResponse resp = postJson(baseUrl + "/crawl",
                gson.toJson(Map.of("keyword", "abc")));

        assertThat(resp.status, is(400));
        assertThat(resp.body, is(notNullValue()));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json, hasKey("error"));
        assertThat(json.get("error").toString(), containsString("Invalid keyword length"));

        verifyNoInteractions(startCrawl, getCrawl, cache);
    }

    @Test
    void shouldReturn400_whenKeywordTooLong() throws Exception {
        String longKeyword = "a".repeat(33); // 33 characters

        HttpResponse resp = postJson(baseUrl + "/crawl",
                gson.toJson(Map.of("keyword", longKeyword)));

        assertThat(resp.status, is(400));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json.get("error").toString(), containsString("Invalid keyword length"));

        verifyNoInteractions(startCrawl, getCrawl, cache);
    }

    @Test
    void shouldReturn400_whenKeywordIsNull() throws Exception {
        HttpResponse resp = postJson(baseUrl + "/crawl", "{}");

        assertThat(resp.status, is(400));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json.get("error").toString(), containsString("Invalid keyword length"));

        verifyNoInteractions(startCrawl, getCrawl, cache);
    }

    @Test
    void shouldReturn400_whenInvalidJson() throws Exception {
        HttpResponse resp = postJson(baseUrl + "/crawl", "{invalid json}");

        assertThat(resp.status, is(400));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json, hasKey("error"));
        assertThat(json.get("error").toString(), containsString("Invalid JSON format"));

        verifyNoInteractions(startCrawl, getCrawl, cache);
    }

    @Test
    void shouldReturn415_whenContentTypeNotJson() throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(baseUrl + "/crawl").openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "text/plain");

        try (OutputStream os = conn.getOutputStream()) {
            os.write("{\"keyword\":\"security\"}".getBytes(StandardCharsets.UTF_8));
        }

        int status = conn.getResponseCode();
        String body = readBody(conn);

        assertThat(status, is(415));

        Map<?, ?> json = gson.fromJson(body, Map.class);
        assertThat(json.get("error").toString(), containsString("Content-Type must be application/json"));

        verifyNoInteractions(startCrawl, getCrawl, cache);
    }

    @Test
    void shouldReturn200AndCachedView_whenCacheHit() throws Exception {
        CrawlView view = createMockCrawlView();
        when(cache.get("id1")).thenReturn(view);

        HttpResponse resp = get(baseUrl + "/crawl/id1");

        assertThat(resp.status, is(200));
        assertThat(resp.body, org.hamcrest.Matchers.startsWith("{"));
        assertThat(resp.body, org.hamcrest.Matchers.endsWith("}"));

        verify(cache, times(1)).get("id1");
        verifyNoMoreInteractions(cache);
        verifyNoInteractions(startCrawl, getCrawl);
    }

    @Test
    void shouldReturn404_whenCacheMissAndRecordNotFound() throws Exception {
        when(cache.get("missing")).thenReturn(null);
        when(getCrawl.execute("missing")).thenReturn(Optional.empty());

        HttpResponse resp = get(baseUrl + "/crawl/missing");

        assertThat(resp.status, is(404));
        assertThat(resp.body, is(notNullValue()));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json, hasKey("error"));
        assertThat(json.get("error"), is("Crawl not found"));

        verify(cache, times(1)).get("missing");
        verify(getCrawl, times(1)).execute("missing");
        verifyNoMoreInteractions(cache, getCrawl);
        verifyNoInteractions(startCrawl);
    }

    @Test
    void shouldReturn200_whenCacheMissAndRecordFound() throws Exception {
        CrawlRecord record = new CrawlRecord("id2", "security", "http://base", Instant.now(), CrawlStatus.PENDING);
        when(cache.get("id2")).thenReturn(null);
        when(getCrawl.execute("id2")).thenReturn(Optional.of(record));

        HttpResponse resp = get(baseUrl + "/crawl/id2");

        assertThat(resp.status, is(200));
        assertThat(resp.body, is(notNullValue()));
        assertThat(resp.body, allOf(org.hamcrest.Matchers.startsWith("{"), org.hamcrest.Matchers.endsWith("}")));

        verify(cache, times(1)).get("id2");
        verify(getCrawl, times(1)).execute("id2");
        verifyNoMoreInteractions(cache, getCrawl);
        verifyNoInteractions(startCrawl);
    }

    @Test
    void shouldReturn500_whenStartCrawlThrowsException() throws Exception {
        when(startCrawl.execute(anyString())).thenThrow(new RuntimeException("Error"));

        HttpResponse resp = postJson(baseUrl + "/crawl",
                gson.toJson(Map.of("keyword", "security")));

        assertThat(resp.status, is(500));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json, hasKey("error"));
        assertThat(json.get("error"), is("Internal server error"));

        verify(startCrawl, times(1)).execute("security");
    }

    @Test
    void shouldReturn500_whenGetCrawlThrowsException() throws Exception {
        when(cache.get("id3")).thenReturn(null);
        when(getCrawl.execute("id3")).thenThrow(new RuntimeException("Database error"));

        HttpResponse resp = get(baseUrl + "/crawl/id3");

        assertThat(resp.status, is(500));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json, hasKey("error"));
        assertThat(json.get("error"), is("Internal server error"));

        verify(cache, times(1)).get("id3");
        verify(getCrawl, times(1)).execute("id3");
    }

    @Test
    void shouldAcceptValidKeywordWithMinLength() throws Exception {
        when(startCrawl.execute("test")).thenReturn("id123");

        HttpResponse resp = postJson(baseUrl + "/crawl",
                gson.toJson(Map.of("keyword", "test")));

        assertThat(resp.status, is(201));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json.get("id"), is("id123"));

        verify(startCrawl, times(1)).execute("test");
    }

    @Test
    void shouldAcceptValidKeywordWithMaxLength() throws Exception {
        String maxKeyword = "a".repeat(32); // 32 characters
        when(startCrawl.execute(maxKeyword)).thenReturn("id456");

        HttpResponse resp = postJson(baseUrl + "/crawl",
                gson.toJson(Map.of("keyword", maxKeyword)));

        assertThat(resp.status, is(201));

        Map<?, ?> json = gson.fromJson(resp.body, Map.class);
        assertThat(json.get("id"), is("id456"));

        verify(startCrawl, times(1)).execute(maxKeyword);
    }

    // Helper methods

    private static HttpResponse postJson(String url, String json) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Accept", "application/json");

        try (OutputStream os = conn.getOutputStream()) {
            os.write(json.getBytes(StandardCharsets.UTF_8));
        }

        return new HttpResponse(conn.getResponseCode(), readBody(conn));
    }

    private static HttpResponse get(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("Accept", "application/json");

        return new HttpResponse(conn.getResponseCode(), readBody(conn));
    }

    private static String readBody(HttpURLConnection conn) throws IOException {
        InputStream is = (conn.getResponseCode() >= 400)
                ? conn.getErrorStream()
                : conn.getInputStream();

        if (is == null) {
            return "";
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            return sb.toString();
        }
    }

    private static int randomFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        }
    }

    private CrawlView createMockCrawlView() {
        CrawlView view = new CrawlView();
        try {
            var idField = view.getClass().getDeclaredField("id");
            idField.setAccessible(true);
            idField.set(view, "id1");

            try {
                var keywordField = view.getClass().getDeclaredField("keyword");
                keywordField.setAccessible(true);
                keywordField.set(view, "security");
            } catch (NoSuchFieldException ignored) {
            }
        } catch (NoSuchFieldException | IllegalAccessException e) {
            throw new RuntimeException("Failed to create mock CrawlView", e);
        }
        return view;
    }

    private static final class HttpResponse {
        final int status;
        final String body;

        HttpResponse(int status, String body) {
            this.status = status;
            this.body = body;
        }

        @Override
        public String toString() {
            return "HttpResponse{status=" + status + ", body='" + body + "'}";
        }
    }
}