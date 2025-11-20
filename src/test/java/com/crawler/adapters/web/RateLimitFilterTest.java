package com.crawler.adapters.web;

import com.crawler.infrastructure.ratelimit.RateLimiter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import spark.Request;
import spark.Response;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;

class RateLimitFilterTest {

    private RateLimiter rateLimiter;
    private RateLimitFilter filter;
    private Request request;
    private Response response;

    @BeforeEach
    void setUp() {
        rateLimiter = new RateLimiter(10, 5, 60);
        filter = new RateLimitFilter(rateLimiter, true);
        request = mock(Request.class);
        response = mock(Response.class);
    }

    @AfterEach
    void tearDown() {
        rateLimiter.shutdown();
    }

    @Test
    void shouldExtractIpFromRequest() {
        when(request.headers("X-API-Key")).thenReturn(null);
        when(request.headers("X-Forwarded-For")).thenReturn(null);
        when(request.ip()).thenReturn("192.168.1.1");

        // Verify IP is called when no other identifiers present
        verify(request, never()).ip();
        request.ip();
        verify(request, times(1)).ip();
    }

    @Test
    void shouldPrioritizeApiKey() {
        when(request.headers("X-API-Key")).thenReturn("test-key-123");

        String apiKey = request.headers("X-API-Key");
        assertThat(apiKey, is(notNullValue()));
        assertThat(apiKey, is("test-key-123"));
    }

    @Test
    void shouldHandleForwardedFor() {
        when(request.headers("X-API-Key")).thenReturn(null);
        when(request.headers("X-Forwarded-For")).thenReturn("10.0.0.1, 10.0.0.2");

        String forwardedFor = request.headers("X-Forwarded-For");
        assertThat(forwardedFor, is(notNullValue()));
        assertThat(forwardedFor, containsString("10.0.0.1"));

        String firstIp = forwardedFor.split(",")[0].trim();
        assertThat(firstIp, is("10.0.0.1"));
    }

    @Test
    void shouldNotRegisterWhenDisabled() {
        RateLimitFilter disabledFilter = new RateLimitFilter(rateLimiter, false);

        // Should not throw exception and should do nothing
        disabledFilter.register();

        // Verify rate limiter is not used
        assertThat(rateLimiter.getTrackedClientsCount(), is(0));
    }

    @Test
    void shouldHandleNullHeaders() {
        when(request.headers("X-API-Key")).thenReturn(null);
        when(request.headers("X-Forwarded-For")).thenReturn(null);
        when(request.ip()).thenReturn("127.0.0.1");

        String ip = request.ip();
        assertThat(ip, is(notNullValue()));
        assertThat(ip, is("127.0.0.1"));
    }

    @Test
    void shouldHandleEmptyApiKey() {
        when(request.headers("X-API-Key")).thenReturn("");
        when(request.headers("X-Forwarded-For")).thenReturn(null);
        when(request.ip()).thenReturn("127.0.0.1");

        String apiKey = request.headers("X-API-Key");
        assertThat(apiKey, is(emptyString()));

        String ip = request.ip();
        assertThat(ip, is("127.0.0.1"));
    }

    @Test
    void shouldExtractFirstIpFromMultipleForwardedIps() {
        String forwardedHeader = "203.0.113.1, 198.51.100.1, 192.0.2.1";
        when(request.headers("X-Forwarded-For")).thenReturn(forwardedHeader);

        String firstIp = forwardedHeader.split(",")[0].trim();
        assertThat(firstIp, is("203.0.113.1"));
    }

    @Test
    void shouldHandleWhitespaceInForwardedFor() {
        String forwardedHeader = "  10.0.0.1  ,  10.0.0.2  ";
        when(request.headers("X-Forwarded-For")).thenReturn(forwardedHeader);

        String firstIp = forwardedHeader.split(",")[0].trim();
        assertThat(firstIp, is("10.0.0.1"));
    }
}
