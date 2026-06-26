package com.crawler.storage;

import com.crawler.core.CrawlResult;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Single dedicated writer thread that drains CrawlResult objects
 * from a BlockingQueue and writes them to a JSON file (one result
 * per line = newline-delimited JSON / NDJSON format).
 *
 * WHY a single writer thread?
 * Concurrent file writes from multiple threads would interleave output
 * and corrupt the file. By funneling all writes through one thread we
 * avoid any file-level synchronization entirely.
 *
 * Usage:
 *   ResultWriter writer = new ResultWriter("results.json");
 *   writer.start();
 *   ...
 *   writer.submit(result);   // called from any worker thread
 *   ...
 *   writer.shutdown();       // drains queue then closes file
 */
public class ResultWriter implements Runnable {

    private static final CrawlResult POISON_PILL = new CrawlResult(
            "__POISON__", "", "", java.util.Collections.emptyList(), -1, 0, -1);

    private final BlockingQueue<CrawlResult> queue      = new LinkedBlockingQueue<>();
    private final String                     outputPath;
    private final Gson                       gson;
    private       Thread                     writerThread;
    private       BufferedWriter             fileWriter;

    public ResultWriter(String outputPath) {
        this.outputPath = outputPath;
        this.gson       = new GsonBuilder().disableHtmlEscaping().create();
    }

    /** Starts the background writer thread and opens the output file. */
    public void start() throws IOException {
        fileWriter   = new BufferedWriter(new FileWriter(outputPath, false));
        writerThread = new Thread(this, "result-writer");
        writerThread.setDaemon(false);
        writerThread.start();
        System.out.println("[ResultWriter] Writing to: " + outputPath);
    }

    /** Called from any worker thread to queue a result for writing. */
    public void submit(CrawlResult result) {
        queue.offer(result);
    }

    /**
     * Signals the writer to finish after draining the queue.
     * Blocks until the writer thread exits.
     */
    public void shutdown() throws InterruptedException {
        queue.offer(POISON_PILL);
        writerThread.join();
    }

    @Override
    public void run() {
        try {
            while (true) {
                // Wait up to 500ms for next result
                CrawlResult result = queue.poll(500, TimeUnit.MILLISECONDS);
                if (result == null) continue;
                if (result == POISON_PILL) break;

                writeResult(result);
            }
            // Drain any remaining items after poison pill
            CrawlResult remaining;
            while ((remaining = queue.poll()) != null) {
                if (remaining != POISON_PILL) writeResult(remaining);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            try { fileWriter.close(); }
            catch (IOException e) { System.err.println("[ResultWriter] Error closing file: " + e.getMessage()); }
            System.out.println("[ResultWriter] File closed.");
        }
    }

    private void writeResult(CrawlResult result) {
        try {
            fileWriter.write(gson.toJson(result));
            fileWriter.newLine();
            fileWriter.flush();
        } catch (IOException e) {
            System.err.println("[ResultWriter] Write error for " + result.getUrl() + ": " + e.getMessage());
        }
    }
}
