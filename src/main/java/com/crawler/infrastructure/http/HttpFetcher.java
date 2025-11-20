package com.crawler.infrastructure.http;

import com.crawler.config.Config;

import java.net.URI;
import java.net.http.*;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

public final class HttpFetcher {
    private static final int httpConnectTimeoutSec = Config.getInt("HTTP_CONNECT_TIMEOUT_SEC");
    private static final int httpRequestTimeoutSec = Config.getInt("HTTP_REQUEST_TIMEOUT_SEC");
    private static final long httpMaxBytes = Config.getLong("HTTP_MAX_BODY_BYTES");
    private static final String httpUserAgent = Config.get("HTTP_USER_AGENT");

    private static final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(httpConnectTimeoutSec)).version(HttpClient.Version.HTTP_2).followRedirects(HttpClient.Redirect.NORMAL).build();

    private HttpFetcher() {
    }

    public static CompletableFuture<String> fetchAsync(String url) {
        HttpRequest req = HttpRequest.newBuilder().uri(URI.create(url)).timeout(Duration.ofSeconds(httpRequestTimeoutSec)).header("User-Agent", httpUserAgent).header("Accept", "text/html,application/xhtml+xml;q=0.9,*/*;q=0.8").GET().build();

        return client.sendAsync(req, HttpResponse.BodyHandlers.ofByteArray()).thenApply(resp -> {
            int code = resp.statusCode();
            if (code != 200) throw new RuntimeException("HTTP " + code + " for " + url);

            byte[] bytes = resp.body();
            if (httpMaxBytes > 0 && bytes.length > httpMaxBytes)
                throw new RuntimeException("Body too large (" + bytes.length + " bytes) for " + url);

            String ctype = resp.headers().firstValue("Content-Type").orElse("");
            if (!looksHtml(ctype)) throw new RuntimeException("Non-HTML Content-Type '" + ctype + "' for " + url);

            Charset cs = charsetFrom(ctype).orElse(StandardCharsets.UTF_8);
            return new String(bytes, cs);
        });
    }

    private static boolean looksHtml(String ctype) {
        String s = ctype.toLowerCase(Locale.ROOT);
        return s.startsWith("text/html") || s.contains("html");
    }

    private static Optional<Charset> charsetFrom(String ctype) {
        for (String part : ctype.split(";")) {
            String p = part.trim().toLowerCase(Locale.ROOT);
            if (p.startsWith("charset=")) {
                String enc = p.substring(8).trim();
                try {
                    return Optional.of(Charset.forName(enc));
                } catch (Exception ignored) {
                }
            }
        }
        return Optional.empty();
    }
}
