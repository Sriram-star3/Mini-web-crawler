package com.crawler.core;

import com.crawler.coordinator.UrlFrontier;
import com.crawler.dedup.BloomFilterDedup;
import com.crawler.fetcher.PageFetcher;
import com.crawler.fetcher.RateLimiter;
import com.crawler.parser.HtmlParser;
import com.crawler.parser.RobotsParser;
import com.crawler.storage.CrawlStats;
import com.crawler.storage.ResultWriter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Central orchestrator.
 *
 * Creates a fixed ThreadPoolExecutor with N worker threads.
 * Each worker:
 *   1. Polls a task from UrlFrontier (blocks until available or timeout)
 *   2. Checks BloomFilter — skips if already seen
 *   3. Checks robots.txt via RobotsParser — skips if disallowed
 *   4. Applies RateLimiter delay for the domain
 *   5. Fetches HTML via PageFetcher
 *   6. Parses HTML via HtmlParser
 *   7. Submits CrawlResult to ResultWriter
 *   8. Adds discovered links back to UrlFrontier
 *   9. Calls frontier.taskDone()
 *
 * Termination: a monitor thread polls isExhausted() every 200ms.
 * Once true, it signals all workers to stop via a volatile flag.
 */
public class CrawlerEngine {

    private final int           threadCount;
    private final int           maxDepth;
    private final UrlFrontier   frontier;
    private final BloomFilterDedup dedup;
    private final PageFetcher   fetcher;
    private final HtmlParser    parser;
    private final RobotsParser  robotsParser;
    private final ResultWriter  writer;
    private final CrawlStats    stats;

    private volatile boolean    running = true;

    public CrawlerEngine(int threadCount,
                         int maxDepth,
                         long rateLimitMs,
                         int timeoutSeconds,
                         String outputPath) throws IOException {
        this.threadCount  = threadCount;
        this.maxDepth     = maxDepth;

        RateLimiter rateLimiter = new RateLimiter(rateLimitMs);

        this.frontier    = new UrlFrontier(maxDepth, 1000);
        this.dedup       = new BloomFilterDedup(100_000, 0.01);
        this.fetcher     = new PageFetcher(rateLimiter, timeoutSeconds);
        this.parser      = new HtmlParser(2000);
        this.robotsParser= new RobotsParser();
        this.stats       = new CrawlStats();
        this.writer      = new ResultWriter(outputPath);
    }

    /** Seed the frontier with starting URLs, then start all threads. */
    public void start(List<String> seedUrls) throws IOException, InterruptedException {
        writer.start();

        for (String url : seedUrls) {
            if (dedup.isNewAndMark(url)) {
                frontier.add(new CrawlTask(url, 0));
            }
        }

        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        for (int i = 0; i < threadCount; i++) {
            pool.submit(this::workerLoop);
        }

        // Monitor thread: shuts down workers when no more work remains
        while (!frontier.isExhausted()) {
            Thread.sleep(200);
        }
        running = false;

        pool.shutdown();
        pool.awaitTermination(30, TimeUnit.SECONDS);
        writer.shutdown();
        stats.printSummary();
    }

    // ----------------------------------------------------------------
    // Worker loop — runs on each thread in the pool
    // ----------------------------------------------------------------
    private void workerLoop() {
        while (running) {
            CrawlTask task;
            try {
                task = frontier.poll(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }

            if (task == null) {
                // Timed out waiting — check running flag and retry
                continue;
            }

            try {
                processTask(task);
            } finally {
                frontier.taskDone();
            }
        }
    }

    private void processTask(CrawlTask task) {
        String url = task.getUrl();

        // Robots check
        if (!robotsParser.isAllowed(url)) {
            System.out.println("[SKIP:robots] " + url);
            stats.incrementSkipped();
            return;
        }

        // Fetch
        PageFetcher.FetchResult fetchResult = fetcher.fetch(url);
        stats.addFetchTime(fetchResult.fetchMs);

        if (!fetchResult.isSuccess()) {
            System.err.println("[FAIL] " + url + " — " + fetchResult.errorMsg);
            stats.incrementFailed();
            return;
        }

        // Parse
        HtmlParser.ParsedPage page = parser.parse(fetchResult.html, url);
        stats.incrementCrawled();
        stats.addLinksDiscovered(page.links.size());

        System.out.println("[OK depth=" + task.getDepth() + "] " + url
                + " | \"" + page.title + "\" | links=" + page.links.size());

        // Store result
        CrawlResult result = new CrawlResult(
                url,
                page.title,
                page.bodyText,
                page.links,
                task.getDepth(),
                System.currentTimeMillis(),
                fetchResult.statusCode
        );
        writer.submit(result);

        // Enqueue discovered links (dedup filters already-seen ones)
        for (String link : page.links) {
            if (dedup.isNewAndMark(link)) {
                frontier.add(new CrawlTask(link, task.getDepth() + 1));
            }
        }
    }
}
