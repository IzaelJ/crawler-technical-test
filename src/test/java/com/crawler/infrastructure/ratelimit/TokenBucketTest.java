package com.crawler.infrastructure.ratelimit;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

@Disabled
class TokenBucketTest {

    private TokenBucket bucket;

    @BeforeEach
    void setUp() {
        bucket = new TokenBucket(10, 5);
    }

    @Test
    void shouldConsumeTokenSuccessfully() {
        assertThat(bucket.tryConsume(), is(true));
        assertThat(bucket.getAvailableTokens(), is(9L));
    }

    @Test
    void shouldRejectWhenEmpty() {
        for (int i = 0; i < 10; i++) {
            bucket.tryConsume();
        }

        assertThat(bucket.tryConsume(), is(false));
        assertThat(bucket.getAvailableTokens(), is(0L));
    }

    @Test
    void shouldRefillTokensOverTime() throws InterruptedException {
        for (int i = 0; i < 10; i++) {
            bucket.tryConsume();
        }

        assertThat(bucket.getAvailableTokens(), is(0L));

        Thread.sleep(1000);

        long available = bucket.getAvailableTokens();
        assertThat(available, is(both(greaterThanOrEqualTo(4L)).and(lessThanOrEqualTo(5L))));
    }

    @Test
    void shouldNotExceedCapacity() throws InterruptedException {
        Thread.sleep(2000);

        long available = bucket.getAvailableTokens();
        assertThat(available, is(10L));
    }

    @Test
    void shouldCalculateRetryTime() {
        for (int i = 0; i < 10; i++) {
            bucket.tryConsume();
        }

        long retryTime = bucket.getTimeUntilNextToken();
        assertThat(retryTime, is(greaterThan(0L)));
        assertThat(retryTime, is(200L));
    }

    @Test
    void shouldHandleConcurrentConsumption() throws InterruptedException {
        int threadCount = 20;
        Thread[] threads = new Thread[threadCount];

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> bucket.tryConsume());
            threads[i].start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        assertThat(bucket.getAvailableTokens(), is(lessThanOrEqualTo(10L)));
        assertThat(bucket.getAvailableTokens(), is(greaterThanOrEqualTo(0L)));
    }

    @Test
    void shouldReturnZeroRetryTimeWhenTokensAvailable() {
        assertThat(bucket.getAvailableTokens(), is(greaterThan(0L)));
        assertThat(bucket.getTimeUntilNextToken(), is(0L));
    }

    @Test
    void shouldMaintainConsistencyAfterMultipleRefills() throws InterruptedException {
        for (int i = 0; i < 5; i++) {
            bucket.tryConsume();
        }
        assertThat(bucket.getAvailableTokens(), is(5L));

        Thread.sleep(1000);

        assertThat(bucket.getAvailableTokens(), is(both(greaterThanOrEqualTo(9L)).and(lessThanOrEqualTo(10L))));
    }
}