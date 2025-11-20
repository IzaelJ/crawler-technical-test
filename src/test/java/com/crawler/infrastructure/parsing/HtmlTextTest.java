package com.crawler.infrastructure.parsing;

import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

class HtmlTextTest {

    @Test
    void shouldExtractBasicVisibleText() {
        String html = "<p>Hello <b>world</b></p>";
        String text = HtmlText.extractVisibleText(html);

        assertThat(text, is("Hello world"));
    }

    @Test
    void shouldIgnoreScriptAndStyleContent() {
        String html = "<style>body{}</style><p>Hi</p><script>alert('x')</script>";
        String text = HtmlText.extractVisibleText(html);

        assertThat(text, is("Hi"));
    }

    @Test
    void shouldIncludeTitleTagContent() {
        String html = "<html><head><title>Title</title></head><body>Body</body></html>";
        String text = HtmlText.extractVisibleText(html);

        assertThat(text, is("Title Body"));
    }

    @Test
    void shouldCollapseMultipleSpaces() {
        String html = "<div>  A&nbsp;  B <span> C </span></div>";
        String text = HtmlText.extractVisibleText(html);

        assertThat(text, is("A B C"));
    }

    @Test
    void shouldHandleMalformedHtmlGracefully() {
        String html = "<html><p><b>Unclosed";
        String text = HtmlText.extractVisibleText(html);

        assertThat("Should still extract partial text", text, not(emptyOrNullString()));
    }

    @Test
    void shouldReturnEmptyStringOnEmptyInput() {
        String text = HtmlText.extractVisibleText("");

        assertThat(text, is(emptyString()));
    }
}