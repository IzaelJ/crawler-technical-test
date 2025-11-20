package com.crawler.application.usecase;

import com.crawler.application.port.out.CrawlRepository;
import com.crawler.domain.entity.CrawlRecord;
import com.crawler.domain.entity.CrawlStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;

class GetCrawlTest {

    private final CrawlRepository repo = mock(CrawlRepository.class);

    @Test
    void shouldReturnRecord_whenIdExists() {
        String id = "abc123";
        CrawlRecord rec = new CrawlRecord(id, "security", "http://example.com", Instant.now(), CrawlStatus.PENDING);
        when(repo.findById(id)).thenReturn(Optional.of(rec));

        GetCrawl usecase = new GetCrawl(repo);

        Optional<CrawlRecord> result = usecase.execute(id);

        assertThat(result.isPresent(), is(true));
        assertThat(result.orElseThrow(), sameInstance(rec));

        verify(repo).findById(id);
        verifyNoMoreInteractions(repo);
    }

    @Test
    void shouldReturnEmpty_whenIdDoesNotExist() {
        String id = "missing";
        when(repo.findById(id)).thenReturn(Optional.empty());

        GetCrawl usecase = new GetCrawl(repo);

        Optional<CrawlRecord> result = usecase.execute(id);

        assertThat(result.isEmpty(), is(true));

        verify(repo).findById(id);
        verifyNoMoreInteractions(repo);
    }
}