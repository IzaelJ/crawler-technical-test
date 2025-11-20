package com.crawler.infrastructure.parsing;

import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;
import java.io.StringReader;

public final class HtmlText {

    private HtmlText() {
    }

    public static String extractVisibleText(String html) {
        StringBuilder sb = new StringBuilder(Math.min(8192, html.length()));

        try {
            new ParserDelegator().parse(new StringReader(html), new TextExtractor(sb), true);
        } catch (Exception e) {
            return "";
        }

        return sb.toString().replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }

    private static class TextExtractor extends HTMLEditorKit.ParserCallback {
        private final StringBuilder sb;
        private boolean inScriptOrStyle = false;

        TextExtractor(StringBuilder sb) {
            this.sb = sb;
        }

        @Override
        public void handleStartTag(HTML.Tag t, MutableAttributeSet a, int pos) {
            if (t == HTML.Tag.SCRIPT || t == HTML.Tag.STYLE) {
                inScriptOrStyle = true;
            }
        }

        @Override
        public void handleEndTag(HTML.Tag t, int pos) {
            if (t == HTML.Tag.SCRIPT || t == HTML.Tag.STYLE) {
                inScriptOrStyle = false;
            }
        }

        @Override
        public void handleText(char[] data, int pos) {
            if (!inScriptOrStyle) {
                sb.append(data).append(' ');
            }
        }
    }
}