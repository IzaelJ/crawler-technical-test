package com.crawler.adapters.web;

import com.crawler.infrastructure.ratelimit.RateLimiter;
import spark.Request;
import spark.Spark;

public class RateLimitFilter {
    private final RateLimiter rateLimiter;
    private final boolean enabled;

    public RateLimitFilter(RateLimiter rateLimiter, boolean enabled) {
        this.rateLimiter = rateLimiter;
        this.enabled = enabled;
    }

    public void register() {
        if (!enabled) {
            return;
        }

        Spark.before("/crawl/*", (request, response) -> {
            String clientId = getClientIdentifier(request);

            if (!rateLimiter.allowRequest(clientId)) {
                long retryAfterMs = rateLimiter.getRetryAfterMs(clientId);
                long retryAfterSeconds = (retryAfterMs / 1000) + 1;

                response.status(429);
                response.header("Retry-After", String.valueOf(retryAfterSeconds));
                response.header("X-RateLimit-Limit", String.valueOf(rateLimiter.getCapacity()));
                response.header("X-RateLimit-Remaining", "0");
                response.type("application/json");

                String errorJson = "{\"error\": \"Rate limit exceeded. Please try again later.\"}";

                Spark.halt(429, errorJson);
            }

            long remaining = rateLimiter.getAvailableTokens(clientId);
            response.header("X-RateLimit-Limit", String.valueOf(rateLimiter.getCapacity()));
            response.header("X-RateLimit-Remaining", String.valueOf(remaining));
        });
    }

    private String getClientIdentifier(Request request) {
        String apiKey = request.headers("X-API-Key");
        if (apiKey != null && !apiKey.isEmpty()) {
            return "api:" + apiKey;
        }

        String forwardedFor = request.headers("X-Forwarded-For");
        if (forwardedFor != null && !forwardedFor.isEmpty()) {
            return "ip:" + forwardedFor.split(",")[0].trim();
        }

        return "ip:" + request.ip();
    }
}