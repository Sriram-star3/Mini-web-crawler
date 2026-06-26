package com.crawler.core;

public class CrawlTask implements Comparable<CrawlTask> {

    private final String url;
    private final int depth;

    public CrawlTask(String url, int depth) {
        this.url   = url;
        this.depth = depth;
    }

    public String getUrl()   { return url; }
    public int    getDepth() { return depth; }

    // Lower depth = higher priority (BFS-style)
    @Override
    public int compareTo(CrawlTask other) {
        return Integer.compare(this.depth, other.depth);
    }

    @Override
    public String toString() {
        return "CrawlTask{url='" + url + "', depth=" + depth + "}";
    }
}
