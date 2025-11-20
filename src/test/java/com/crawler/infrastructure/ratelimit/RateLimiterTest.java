package com.crawler.infrastructure.ratelimit;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

@Disabled
class RateLimiterTest {

    private RateLimiter rateLimiter;

    @BeforeEach
    void setUp() {
        rateLimiter = new RateLimiter(10, 5, 1);
    }

    @AfterEach
    void tearDown() {
        rateLimiter.shutdown();
    }

    @Test
    void shouldAllowRequestsUnderLimit() {
        assertThat(rateLimiter.allowRequest("client1"), is(true));
        assertThat(rateLimiter.allowRequest("client1"), is(true));
        assertThat(rateLimiter.getAvailableTokens("client1"), is(8L));
    }

    @Test
    void shouldRejectRequestsOverLimit() {
        String clientId = "client1";

        for (int i = 0; i < 10; i++) {
            assertThat(rateLimiter.allowRequest(clientId), is(true));
        }

        assertThat(rateLimiter.allowRequest(clientId), is(false));
    }

    @Test
    void shouldTrackMultipleClientsIndependently() {
        assertThat(rateLimiter.allowRequest("client1"), is(true));
        assertThat(rateLimiter.allowRequest("client2"), is(true));

        assertThat(rateLimiter.getAvailableTokens("client1"), is(9L));
        assertThat(rateLimiter.getAvailableTokens("client2"), is(9L));
        assertThat(rateLimiter.getTrackedClientsCount(), is(2));
    }

    @Test
    void shouldReturnCorrectRetryTime() {
        String clientId = "client1";

        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(clientId);
        }

        long retryTime = rateLimiter.getRetryAfterMs(clientId);
        assertThat(retryTime, is(greaterThan(0L)));
        assertThat(retryTime, is(200L));
    }

    @Test
    void shouldRemoveClient() {
        rateLimiter.allowRequest("client1");
        assertThat(rateLimiter.getTrackedClientsCount(), is(1));

        rateLimiter.removeClient("client1");
        assertThat(rateLimiter.getTrackedClientsCount(), is(0));
    }

    @Test
    void shouldCleanupInactiveClients() throws InterruptedException {
        rateLimiter.allowRequest("client1");
        assertThat(rateLimiter.getTrackedClientsCount(), is(1));

        Thread.sleep(65000);

        assertThat(rateLimiter.getTrackedClientsCount(), is(0));
    }

    @Test
    void shouldReturnCapacityForNewClient() {
        assertThat(rateLimiter.getAvailableTokens("newClient"), is(10L));
        assertThat(rateLimiter.getCapacity(), is(10L));
    }

    @Test
    void shouldReturnZeroRetryTimeForNewClient() {
        assertThat(rateLimiter.getRetryAfterMs("newClient"), is(0L));
    }

    @Test
    void shouldHandleMultipleClientsExceedingLimit() {
        String client1 = "client1";
        String client2 = "client2";

        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(client1);
            rateLimiter.allowRequest(client2);
        }

        assertThat(rateLimiter.allowRequest(client1), is(false));
        assertThat(rateLimiter.allowRequest(client2), is(false));
        assertThat(rateLimiter.getTrackedClientsCount(), is(2));
    }

    @Test
    void shouldAllowRequestsAfterRefill() throws InterruptedException {
        String clientId = "client1";

        for (int i = 0; i < 10; i++) {
            rateLimiter.allowRequest(clientId);
        }

        assertThat(rateLimiter.allowRequest(clientId), is(false));

        Thread.sleep(1000);

        assertThat(rateLimiter.allowRequest(clientId), is(true));
    }

    @Test
    void shouldHandleConcurrentRequests() throws InterruptedException {
        String clientId = "client1";
        int threadCount = 20;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> rateLimiter.allowRequest(clientId));
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        assertThat(rateLimiter.getAvailableTokens(clientId), is(lessThanOrEqualTo(10L)));
        assertThat(rateLimiter.getAvailableTokens(clientId), is(greaterThanOrEqualTo(0L)));
    }
}