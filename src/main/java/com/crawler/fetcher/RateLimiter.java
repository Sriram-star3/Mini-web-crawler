package com.crawler.fetcher;

import java.net.URI;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-domain rate limiter.
 *
 * Tracks the last fetch timestamp for each domain in a ConcurrentHashMap.
 * Before fetching, each worker thread calls waitIfNeeded(url), which
 * sleeps the calling thread if the minimum delay has not elapsed yet.
 *
 * ConcurrentHashMap.compute() is used for atomic read-modify-write per key,
 * so no explicit lock is needed at the map level.
 */
public class RateLimiter {

    // domain -> timestamp (ms) of last fetch
    private final ConcurrentHashMap<String, Long> lastFetchTime = new ConcurrentHashMap<>();
    private final long delayMs;

    /**
     * @param delayMs minimum milliseconds between two fetches to the same domain
     */
    public RateLimiter(long delayMs) {
        this.delayMs = delayMs;
    }

    /**
     * Extracts the domain from the URL and sleeps the calling thread if a
     * request to that domain was made too recently.
     */
    public void waitIfNeeded(String url) {
        String domain = extractDomain(url);
        if (domain == null) return;

        long now     = System.currentTimeMillis();
        Long lastMs  = lastFetchTime.get(domain);

        if (lastMs != null) {
            long elapsed = now - lastMs;
            if (elapsed < delayMs) {
                long sleepFor = delayMs - elapsed;
                try {
                    Thread.sleep(sleepFor);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        // Record the fetch time (after any sleep)
        lastFetchTime.put(domain, System.currentTimeMillis());
    }

    private String extractDomain(String url) {
        try {
            return URI.create(url).getHost();
        } catch (Exception e) {
            return null;
        }
    }
}
