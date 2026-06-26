package com.crawler.storage;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public class CrawlStats {

    private final AtomicInteger pagesCrawled   = new AtomicInteger(0);
    private final AtomicInteger pagesFailed    = new AtomicInteger(0);
    private final AtomicInteger pagesSkipped   = new AtomicInteger(0); // dedup hits
    private final AtomicInteger linksDiscovered= new AtomicInteger(0);
    private final AtomicLong    totalFetchMs   = new AtomicLong(0);
    private final long          startTimeMs    = System.currentTimeMillis();

    public void incrementCrawled()               { pagesCrawled.incrementAndGet(); }
    public void incrementFailed()                { pagesFailed.incrementAndGet(); }
    public void incrementSkipped()               { pagesSkipped.incrementAndGet(); }
    public void addLinksDiscovered(int count)    { linksDiscovered.addAndGet(count); }
    public void addFetchTime(long ms)            { totalFetchMs.addAndGet(ms); }

    public int  getPagesCrawled()    { return pagesCrawled.get(); }
    public int  getPagesFailed()     { return pagesFailed.get(); }
    public int  getPagesSkipped()    { return pagesSkipped.get(); }
    public int  getLinksDiscovered() { return linksDiscovered.get(); }

    public double avgFetchMs() {
        int crawled = pagesCrawled.get();
        return crawled == 0 ? 0.0 : (double) totalFetchMs.get() / crawled;
    }

    public long elapsedSeconds() {
        return (System.currentTimeMillis() - startTimeMs) / 1000;
    }

    public void printSummary() {
        System.out.println("\n===== Crawl Summary =====");
        System.out.println("Pages crawled   : " + pagesCrawled.get());
        System.out.println("Pages failed    : " + pagesFailed.get());
        System.out.println("Pages skipped   : " + pagesSkipped.get());
        System.out.println("Links discovered: " + linksDiscovered.get());
        System.out.printf ("Avg fetch time  : %.1f ms%n", avgFetchMs());
        System.out.println("Elapsed time    : " + elapsedSeconds() + "s");
        System.out.println("=========================\n");
    }
}
