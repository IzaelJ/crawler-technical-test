package com.crawler.infrastructure.parsing;

import javax.swing.text.MutableAttributeSet;
import javax.swing.text.html.HTML;
import javax.swing.text.html.HTMLEditorKit;
import javax.swing.text.html.parser.ParserDelegator;
import java.io.StringReader;
import java.net.IDN;
import java.net.URI;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

public final class LinkExtractor {

    private LinkExtractor() {
    }

    public static Set<String> extractSameOriginLinks(String baseUrl, String html) {
        LinkedHashSet<String> out = new LinkedHashSet<>();

        final URI base;
        try {
            URI tmp = URI.create(baseUrl);
            String baseHostAscii = hostAscii(tmp);
            base = new URI(tmp.getScheme(), tmp.getUserInfo(), baseHostAscii, tmp.getPort(), tmp.getPath(), tmp.getQuery(), tmp.getFragment());
        } catch (Exception e) {
            return out;
        }

        final String baseScheme = lower(base.getScheme());
        final String baseHost = hostAscii(base);
        final int basePort = effectivePort(base);
        if (baseScheme == null || baseHost == null) return out;

        try {
            new ParserDelegator().parse(new StringReader(html), new AnchorParser(base, baseScheme, baseHost, basePort, out), true);
        } catch (Exception ignore) {
        }

        return out;
    }

    private static class AnchorParser extends HTMLEditorKit.ParserCallback {
        private final URI base;
        private final String baseScheme;
        private final String baseHost;
        private final int basePort;
        private final Set<String> out;

        AnchorParser(URI base, String baseScheme, String baseHost, int basePort, Set<String> out) {
            this.base = base;
            this.baseScheme = baseScheme;
            this.baseHost = baseHost;
            this.basePort = basePort;
            this.out = out;
        }

        @Override
        public void handleStartTag(HTML.Tag tag, MutableAttributeSet attrs, int pos) {
            handle(tag, attrs);
        }

        @Override
        public void handleSimpleTag(HTML.Tag tag, MutableAttributeSet attrs, int pos) {
            handle(tag, attrs);
        }

        private void handle(HTML.Tag tag, MutableAttributeSet attrs) {
            if (tag != HTML.Tag.A) return;

            Object hrefObj = attrs.getAttribute(HTML.Attribute.HREF);
            if (!(hrefObj instanceof String)) return;
            String raw = ((String) hrefObj).trim();
            if (raw.isEmpty()) return;

            String low = raw.toLowerCase(Locale.ROOT);
            if (low.startsWith("javascript:") || low.startsWith("mailto:") || low.startsWith("tel:") || low.startsWith("data:"))
                return;

            URI resolved = resolve(base, raw);
            if (resolved == null) return;

            if (resolved.getFragment() != null) {
                resolved = stripFragment(resolved);
            }

            String path = resolved.getPath();
            if (path != null && (path.contains("/./") || path.contains("../") || path.contains("/.."))) {
                resolved = resolved.normalize();
                path = resolved.getPath();
            }
            if (path != null && path.contains("..")) return;

            String scheme = lower(resolved.getScheme());
            if (!("http".equals(scheme) || "https".equals(scheme))) return;

            String hostAscii = hostAscii(resolved);
            if (hostAscii == null) return;
            int port = effectivePort(resolved);

            if (eq(scheme, baseScheme) && eq(hostAscii, baseHost) && port == basePort) {
                out.add(withAsciiHost(resolved, hostAscii).toString());
            }
        }
    }

    private static URI resolve(URI base, String href) {
        try {
            if (href.startsWith("//")) return new URI(base.getScheme() + ":" + href);
            return base.resolve(new URI(href));
        } catch (Exception e) {
            return null;
        }
    }

    private static URI stripFragment(URI u) {
        try {
            return new URI(u.getScheme(), u.getUserInfo(), u.getHost(), u.getPort(), u.getPath(), u.getQuery(), null);
        } catch (Exception e) {
            return u;
        }
    }

    private static int effectivePort(URI u) {
        if (u.getPort() != -1) return u.getPort();
        return "https".equalsIgnoreCase(u.getScheme()) ? 443 : 80;
    }

    private static String lower(String s) {
        return s == null ? null : s.toLowerCase(Locale.ROOT);
    }

    private static boolean eq(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private static String hostAscii(URI u) {
        try {
            String host = u.getHost();
            if (host != null) return IDN.toASCII(host);
            String auth = u.getRawAuthority();
            if (auth == null || auth.isEmpty()) return null;
            int at = auth.lastIndexOf('@');
            if (at >= 0) auth = auth.substring(at + 1);
            int colon = auth.lastIndexOf(':');
            if (colon >= 0) auth = auth.substring(0, colon);
            return auth.isEmpty() ? null : IDN.toASCII(auth);
        } catch (Exception e) {
            return null;
        }
    }

    private static URI withAsciiHost(URI u, String asciiHost) {
        try {
            return new URI(u.getScheme(), u.getUserInfo(), asciiHost, u.getPort(), u.getPath(), u.getQuery(), u.getFragment());
        } catch (Exception e) {
            return u;
        }
    }
}
