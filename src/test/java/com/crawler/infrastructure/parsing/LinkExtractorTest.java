package com.crawler.infrastructure.parsing;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

class LinkExtractorTest {

    private static final String BASE = "http://example.com";

    @Test
    void shouldExtractAbsoluteSameOriginLink() {
        String html = "<a href=\"http://example.com/page.html\">link</a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links, hasSize(1));
        assertThat(links.iterator().next(), endsWith("/page.html"));
    }

    @Test
    void shouldResolveRelativeLinks() {
        String html = "<a href=\"/a.html\">A</a><a href=\"sub/b.html\">B</a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE + "/index.html", html);

        assertThat(links, hasItems("http://example.com/a.html", "http://example.com/sub/b.html"));
    }

    @Test
    void shouldIgnoreExternalLinks() {
        String html = "<a href=\"http://other.com/x.html\">x</a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links, is(empty()));
    }

    @Test
    void shouldIgnoreInvalidAndJavascriptLinks() {
        String html = "<a href=\"javascript:alert('x')\"></a>" + "<a href=\"mailto:test@example.com\"></a>" + "<a href=\"data:image/png;base64,...\"></a>" + "<a href=\"tel:+123\"></a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links, is(empty()));
    }

    @Test
    void shouldHandleProtocolRelativeUrls() {
        String html = "<a href=\"//example.com/rel.html\">link</a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links, hasItem("http://example.com/rel.html"));
    }

    @Test
    void shouldStripFragments() {
        String html = "<a href=\"/page.html#section1\">Page</a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links.iterator().next(), not(containsString("#")));
    }

    @Test
    void shouldNormalizePathsAndIgnoreTraversal() {
        String html = "<a href=\"/a/../b/./c.html\">ok</a>" + "<a href=\"/a/../../evil.html\">skip</a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links, hasItem("http://example.com/b/c.html"));
        assertThat(links, not(hasItem(endsWith("evil.html"))));
    }

    @Test
    void shouldIgnoreNonHttpSchemes() {
        String html = "<a href=\"ftp://example.com/file.txt\"></a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links, is(empty()));
    }

    @Test
    void shouldReturnEmptySetForMalformedBase() {
        Set<String> links = LinkExtractor.extractSameOriginLinks("::::bad", "<a href='/x.html'></a>");

        assertThat(links, is(empty()));
    }

    @Test
    void shouldIgnoreInvalidHrefValues() {
        String html = "<a href=\"::::bad::::\"></a>" + "<a href=\"\"></a>" + "<a>no href</a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links, is(empty()));
    }

    @Test
    void shouldHandleIdnDomainsProperly() {
        String html = "<a href=\"http://exämple.com/page.html\"></a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks("http://exämple.com", html);

        assertThat(links, hasItem("http://xn--exmple-cua.com/page.html"));
    }

    @Test
    void shouldBeDeterministicAndUnique() {
        String html = "<a href=\"/dup.html\">1</a><a href=\"/dup.html\">2</a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat("Should store unique URLs only", links, hasSize(1));
    }

    @Test
    void shouldIgnoreNonAnchorTags() {
        String html = "<link href=\"/style.css\"><img src=\"/img.jpg\"><a href=\"/ok.html\"></a>";
        Set<String> links = LinkExtractor.extractSameOriginLinks(BASE, html);

        assertThat(links, hasSize(1));
        assertThat(links.iterator().next(), endsWith("/ok.html"));
    }
}