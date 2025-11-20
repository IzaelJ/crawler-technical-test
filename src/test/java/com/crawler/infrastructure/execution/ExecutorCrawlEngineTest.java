package com.crawler.infrastructure.execution;

import com.crawler.domain.entity.CrawlRecord;
import com.crawler.domain.entity.CrawlStatus;
import com.crawler.infrastructure.cache.CrawlViewCache;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ExecutorCrawlEngineTest {

    private ExecutorCrawlEngine engine;

    @AfterEach
    void tearDown() {
        if (engine != null) engine.close();
    }

    private CrawlRecord newRecord() {
        return new CrawlRecord("id-1", "security", "http://example/", Instant.now(), CrawlStatus.PENDING);
    }

    @Test
    void shouldSetDoneAndUpdateViewTwice_whenWorkerSucceeds() {
        CrawlWorker worker = mock(CrawlWorker.class);
        when(worker.run(any(), any(), any())).thenReturn(CrawlWorker.Result.SUCCESS);

        CrawlViewCache cache = mock(CrawlViewCache.class);
        engine = new ExecutorCrawlEngine(1, 2, 2, worker, cache);

        CrawlRecord rec = newRecord();
        engine.run(rec);
        engine.close();

        assertThat(rec.status, is(CrawlStatus.DONE));
        assertThat(rec.startedAt, notNullValue());
        assertThat(rec.finishedAt, notNullValue());
        assertThat(rec.startedAt.isBefore(rec.finishedAt) || rec.startedAt.equals(rec.finishedAt), is(true));

        verify(cache, times(2)).updateNow(eq(rec));
        verify(worker, times(1)).run(eq(rec), any(), eq(cache));
    }

    @Test
    void shouldSetFailedAndStillUpdateView_whenWorkerFails() {
        CrawlWorker worker = mock(CrawlWorker.class);
        when(worker.run(any(), any(), any())).thenReturn(CrawlWorker.Result.FAILED);

        CrawlViewCache cache = mock(CrawlViewCache.class);
        engine = new ExecutorCrawlEngine(1, 1, 1, worker, cache);

        CrawlRecord rec = newRecord();
        engine.run(rec);
        engine.close();

        assertThat(rec.status, is(CrawlStatus.FAILED));
        assertThat(rec.finishedAt, notNullValue());
        verify(cache, times(2)).updateNow(eq(rec));
    }

    @Test
    void shouldSetCancelledAndHandleViewCacheFailure_whenCacheThrowsException() {
        CrawlWorker worker = mock(CrawlWorker.class);
        when(worker.run(any(), any(), any())).thenReturn(CrawlWorker.Result.CANCELLED);

        CrawlViewCache cache = mock(CrawlViewCache.class);
        doThrow(new RuntimeException("boom-1"))
                .when(cache).updateNow(org.mockito.ArgumentMatchers.any(CrawlRecord.class));

        engine = new ExecutorCrawlEngine(1, 1, 1, worker, cache);
        CrawlRecord rec = newRecord();
        engine.run(rec);
        engine.close();

        assertThat(rec.status, is(CrawlStatus.CANCELLED));
        assertThat(rec.finishedAt, notNullValue());
        verify(cache, atLeastOnce()).updateNow(eq(rec));
    }
}