package com.crawler.infrastructure.ratelimit;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

@Disabled
class RateLimiterIntegrationTest {

    private RateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new RateLimiter(100, 10, 1);
    }

    @AfterEach
    void tearDown() {
        rateLimiter.shutdown();
    }

    @Test
    void shouldHandleHighConcurrency() throws InterruptedException, ExecutionException {
        int threadCount = 50;
        int requestsPerThread = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);

        List<Future<Integer>> futures = new ArrayList<>();

        for (int i = 0; i < threadCount; i++) {
            final String clientId = "client" + (i % 5);

            Future<Integer> future = executor.submit(() -> {
                int allowed = 0;
                for (int j = 0; j < requestsPerThread; j++) {
                    if (rateLimiter.allowRequest(clientId)) {
                        allowed++;
                    }
                }
                return allowed;
            });

            futures.add(future);
        }

        int totalAllowed = 0;
        for (Future<Integer> future : futures) {
            totalAllowed += future.get();
        }

        executor.shutdown();

        assertThat(totalAllowed, is(lessThanOrEqualTo(500)));
        assertThat(totalAllowed, is(greaterThan(0)));
        assertThat(rateLimiter.getTrackedClientsCount(), is(lessThanOrEqualTo(5)));
    }

    @Test
    void shouldRecoverAfterRateLimit() throws InterruptedException {
        String clientId = "client1";

        for (int i = 0; i < 100; i++) {
            rateLimiter.allowRequest(clientId);
        }

        assertThat(rateLimiter.allowRequest(clientId), is(false));

        Thread.sleep(5000);

        int allowedAfterWait = 0;
        for (int i = 0; i < 60; i++) {
            if (rateLimiter.allowRequest(clientId)) {
                allowedAfterWait++;
            }
        }

        assertThat(allowedAfterWait, is(greaterThan(40)));
        assertThat(allowedAfterWait, is(lessThanOrEqualTo(60)));
    }

    @Test
    void shouldIsolateClientLimits() {

        for (int i = 0; i < 100; i++) {
            rateLimiter.allowRequest("client1");
        }

        assertThat(rateLimiter.allowRequest("client1"), is(false));
        assertThat(rateLimiter.allowRequest("client2"), is(true));
        assertThat(rateLimiter.allowRequest("client3"), is(true));
    }
}