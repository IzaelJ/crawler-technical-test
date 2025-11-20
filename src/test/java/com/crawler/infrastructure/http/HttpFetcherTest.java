package com.crawler.infrastructure.http;

import org.junit.jupiter.api.*;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

class HttpFetcherTest {

    private static com.sun.net.httpserver.HttpServer server;
    private static String baseUrl;

    @BeforeAll
    static void startServer() throws IOException {
        server = com.sun.net.httpserver.HttpServer.create(new InetSocketAddress(0), 0);
        int port = server.getAddress().getPort();
        baseUrl = "http://localhost:" + port;

        server.createContext("/ok", exchange -> {
            byte[] body = "<html><body>Hello</body></html>".getBytes();
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/json", exchange -> {
            byte[] body = "{\"x\":1}".getBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/missing", exchange -> {
            byte[] body = "Not Found".getBytes();
            exchange.sendResponseHeaders(404, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });

        server.createContext("/big", exchange -> {
            String stringGreaterThanLimit = "<html><body>" +
                    "A".repeat(2_000_000) +
                    "</body></html>";
            byte[] body = stringGreaterThanLimit.getBytes();
            exchange.getResponseHeaders().add("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(body); }
        });

        server.start();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void shouldFetchHtmlSuccessfully() throws Exception {
        String html = HttpFetcher.fetchAsync(baseUrl + "/ok").get();

        assertThat("Expected HTML body to contain 'Hello'", html, containsString("Hello"));
    }

    @Test
    void shouldThrowForNonHtmlContent() {
        CompletableFuture<String> future = HttpFetcher.fetchAsync(baseUrl + "/json");

        ExecutionException ex = Assertions.assertThrows(ExecutionException.class, future::get);
        assertThat(ex.getCause().getMessage(), containsString("Non-HTML"));
    }

    @Test
    void shouldThrowForNon200Status() {
        CompletableFuture<String> future = HttpFetcher.fetchAsync(baseUrl + "/missing");

        ExecutionException ex = Assertions.assertThrows(ExecutionException.class, future::get);
        assertThat(ex.getCause().getMessage(), containsString("HTTP 404"));
    }

    @Test
    void shouldFailWhenBodyExceedsConfiguredMaxBytes() {
        CompletableFuture<String> future = HttpFetcher.fetchAsync(baseUrl + "/big");

        ExecutionException ex = Assertions.assertThrows(ExecutionException.class, future::get);
        assertThat(ex.getCause().getMessage(), containsString("Body too large"));
    }
}