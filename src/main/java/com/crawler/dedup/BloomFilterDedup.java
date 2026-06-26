package com.crawler.dedup;

import com.google.common.hash.BloomFilter;
import com.google.common.hash.Funnels;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Thread-safe URL deduplication using a Guava BloomFilter.
 *
 * Trade-off: probabilistic — extremely small false-positive rate
 * (a seen URL might very rarely be treated as unseen) but O(1) time
 * and constant memory regardless of how many URLs are inserted.
 *
 * The ReentrantLock ensures only one thread checks-and-inserts at a
 * time, preventing two threads from both seeing a URL as "new".
 */
public class BloomFilterDedup {

    private final BloomFilter<String> bloomFilter;
    private final ReentrantLock       lock = new ReentrantLock();

    /**
     * @param expectedInsertions  estimated total URLs to crawl
     * @param falsePositiveRate   e.g. 0.01 = 1% chance of false positive
     */
    public BloomFilterDedup(int expectedInsertions, double falsePositiveRate) {
        this.bloomFilter = BloomFilter.create(
                Funnels.stringFunnel(StandardCharsets.UTF_8),
                expectedInsertions,
                falsePositiveRate
        );
    }

    /**
     * Returns true if the URL is new (not seen before) AND marks it as seen.
     * Returns false if the URL was already seen (skip it).
     *
     * Atomically checks + inserts under lock to prevent race conditions.
     */
    public boolean isNewAndMark(String url) {
        lock.lock();
        try {
            if (bloomFilter.mightContain(url)) {
                return false; // already seen (or very rare false positive)
            }
            bloomFilter.put(url);
            return true;
        } finally {
            lock.unlock();
        }
    }

    /** Convenience: just check without marking (non-mutating, but still locked). */
    public boolean mightHaveSeen(String url) {
        lock.lock();
        try {
            return bloomFilter.mightContain(url);
        } finally {
            lock.unlock();
        }
    }
}
