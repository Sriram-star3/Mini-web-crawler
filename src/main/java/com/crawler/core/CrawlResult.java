package com.crawler.core;

import java.util.List;

public class CrawlResult {

    private final String       url;
    private final String       title;
    private final String       bodyText;
    private final List<String> outgoingLinks;
    private final int          depth;
    private final long         fetchedAtMs;
    private final int          statusCode;

    public CrawlResult(String url,
                       String title,
                       String bodyText,
                       List<String> outgoingLinks,
                       int depth,
                       long fetchedAtMs,
                       int statusCode) {
        this.url           = url;
        this.title         = title;
        this.bodyText      = bodyText;
        this.outgoingLinks = outgoingLinks;
        this.depth         = depth;
        this.fetchedAtMs   = fetchedAtMs;
        this.statusCode    = statusCode;
    }

    public String       getUrl()           { return url; }
    public String       getTitle()         { return title; }
    public String       getBodyText()      { return bodyText; }
    public List<String> getOutgoingLinks() { return outgoingLinks; }
    public int          getDepth()         { return depth; }
    public long         getFetchedAtMs()   { return fetchedAtMs; }
    public int          getStatusCode()    { return statusCode; }

    @Override
    public String toString() {
        return "CrawlResult{url='" + url + "', title='" + title
                + "', links=" + outgoingLinks.size()
                + ", depth=" + depth + "}";
    }
}
