package com.crawler.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses raw HTML using Jsoup.
 *
 * Extracts:
 *   - Page title
 *   - Body text (trimmed, no HTML tags)
 *   - All absolute outgoing links (href attributes on <a> tags)
 *
 * This class is stateless and thread-safe — Jsoup.parse() creates a
 * new Document per call, so multiple worker threads can call parse()
 * concurrently without any synchronization.
 */
public class HtmlParser {

    private final int maxBodyChars;

    /**
     * @param maxBodyChars max characters to keep from body text (0 = unlimited)
     */
    public HtmlParser(int maxBodyChars) {
        this.maxBodyChars = maxBodyChars;
    }

    public ParsedPage parse(String html, String baseUrl) {
        Document doc   = Jsoup.parse(html, baseUrl);
        String title   = doc.title().trim();
        String body    = extractBodyText(doc);
        List<String> links = extractLinks(doc, baseUrl);
        return new ParsedPage(title, body, links);
    }

    private String extractBodyText(Document doc) {
        String text = doc.body() != null ? doc.body().text() : "";
        if (maxBodyChars > 0 && text.length() > maxBodyChars) {
            text = text.substring(0, maxBodyChars);
        }
        return text.trim();
    }

    private List<String> extractLinks(Document doc, String baseUrl) {
        List<String> links = new ArrayList<>();
        Elements anchors   = doc.select("a[href]");
        for (Element anchor : anchors) {
            String absHref = anchor.absUrl("href");
            if (!absHref.isEmpty() && isHttpUrl(absHref)) {
                // Normalize: strip fragment (#section)
                int hashIdx = absHref.indexOf('#');
                if (hashIdx != -1) {
                    absHref = absHref.substring(0, hashIdx);
                }
                if (!absHref.isEmpty()) {
                    links.add(absHref);
                }
            }
        }
        return links;
    }

    private boolean isHttpUrl(String url) {
        return url.startsWith("http://") || url.startsWith("https://");
    }

    // ----------------------------------------------------------------
    // Inner result holder (no need for a separate file at this scale)
    // ----------------------------------------------------------------
    public static class ParsedPage {
        public final String       title;
        public final String       bodyText;
        public final List<String> links;

        public ParsedPage(String title, String bodyText, List<String> links) {
            this.title    = title;
            this.bodyText = bodyText;
            this.links    = links;
        }
    }
}
