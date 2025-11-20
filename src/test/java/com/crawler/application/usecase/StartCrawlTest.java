package com.crawler.application.usecase;

import com.crawler.application.port.out.CrawlEngine;
import com.crawler.application.port.out.CrawlRepository;
import com.crawler.domain.entity.CrawlRecord;
import com.crawler.domain.entity.CrawlStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class StartCrawlTest {

    private final CrawlRepository repo = mock(CrawlRepository.class);
    private final CrawlEngine engine = mock(CrawlEngine.class);

    @Test
    void shouldSaveRecordAndRunEngine_whenKeywordIsValid() {
        StartCrawl uc = new StartCrawl(repo, engine, "http://example.com");

        String id = uc.execute("security");

        ArgumentCaptor<CrawlRecord> recCap = ArgumentCaptor.forClass(CrawlRecord.class);
        verify(repo).save(recCap.capture());
        CrawlRecord saved = recCap.getValue();

        assertThat(saved.keyword, is("security"));
        assertThat(saved.baseUrl, is("http://example.com"));
        assertThat(saved.status, is(CrawlStatus.PENDING));
        assertThat(id, not(isEmptyOrNullString()));
        verify(engine).run(saved);
        verifyNoMoreInteractions(repo, engine);
    }

    @Test
    void shouldRejectKeyword_whenNullOrBlank() {
        StartCrawl uc = new StartCrawl(repo, engine, "http://example.com");

        assertThrows(IllegalArgumentException.class, () -> uc.execute(null));
        assertThrows(IllegalArgumentException.class, () -> uc.execute("   "));

        verifyNoInteractions(repo, engine);
    }

    @Test
    void shouldThrow_whenBaseUrlIsInvalid() {
        StartCrawl uc = new StartCrawl(repo, engine, "::::bad::::");

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> uc.execute("k"));
        assertThat(ex.getMessage(), containsString("BASE_URL is not valid"));

        verifyNoInteractions(repo, engine);
    }
}
