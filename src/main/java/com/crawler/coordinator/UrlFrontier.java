package com.crawler.coordinator;

import com.crawler.core.CrawlTask;

import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Central task queue for the crawler.
 *
 * Wraps a PriorityBlockingQueue<CrawlTask> so that shallower pages
 * (lower depth) are crawled before deeper ones — BFS ordering.
 *
 * Also tracks activeTaskCount: the number of tasks currently being
 * processed by worker threads. The crawl is done when both the queue
 * is empty AND activeTaskCount == 0.
 */
public class UrlFrontier {

    private final PriorityBlockingQueue<CrawlTask> queue;
    private final int                              maxDepth;
    private final AtomicInteger                    activeTaskCount = new AtomicInteger(0);

    public UrlFrontier(int maxDepth, int initialCapacity) {
        this.maxDepth = maxDepth;
        this.queue    = new PriorityBlockingQueue<>(initialCapacity);
    }

    /**
     * Add a new URL to the frontier.
     * Ignored if it would exceed maxDepth.
     */
    public void add(CrawlTask task) {
        if (task.getDepth() <= maxDepth) {
            queue.offer(task);
        }
    }

    /**
     * Blocking poll: waits up to timeoutMs for a task to become available.
     * Returns null on timeout (use this to detect idle state).
     * Increments activeTaskCount on a successful take.
     */
    public CrawlTask poll(long timeoutMs) throws InterruptedException {
        CrawlTask task = queue.poll(timeoutMs, TimeUnit.MILLISECONDS);
        if (task != null) {
            activeTaskCount.incrementAndGet();
        }
        return task;
    }

    /**
     * Called by a worker thread after it finishes processing a task
     * (success or failure). Decrements activeTaskCount.
     */
    public void taskDone() {
        activeTaskCount.decrementAndGet();
    }

    /**
     * Returns true when there is no more work to do:
     * queue is empty AND no tasks are being processed.
     */
    public boolean isExhausted() {
        return queue.isEmpty() && activeTaskCount.get() == 0;
    }

    public int pendingCount() { return queue.size(); }
    public int activeCount()  { return activeTaskCount.get(); }
}
