package com.crawler;

import com.crawler.core.CrawlerEngine;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * Entry point. Reads configuration from crawler.properties and
 * hands off to CrawlerEngine.
 *
 * crawler.properties keys:
 *   seed.urls        — comma-separated list of starting URLs
 *   thread.count     — number of worker threads        (default: 4)
 *   max.depth        — maximum crawl depth             (default: 2)
 *   rate.limit.ms    — ms delay between same-domain fetches (default: 1000)
 *   timeout.seconds  — HTTP connect/read timeout       (default: 10)
 *   output.file      — path to results JSON file       (default: results.json)
 */
public class Main {

    public static void main(String[] args) throws IOException, InterruptedException {
        Properties props = loadProperties();

        String   seedRaw       = props.getProperty("seed.urls", "https://example.com");
        int      threadCount   = Integer.parseInt(props.getProperty("thread.count",   "4"));
        int      maxDepth      = Integer.parseInt(props.getProperty("max.depth",      "2"));
        long     rateLimitMs   = Long.parseLong  (props.getProperty("rate.limit.ms",  "1000"));
        int      timeoutSec    = Integer.parseInt(props.getProperty("timeout.seconds","10"));
        String   outputFile    = props.getProperty("output.file", "results.json");

        List<String> seedUrls = Arrays.stream(seedRaw.split(","))
                .map(String::trim)
                .filter(u -> !u.isEmpty())
                .collect(Collectors.toList());

        System.out.println("=== Mini Web Crawler ===");
        System.out.println("Seeds      : " + seedUrls);
        System.out.println("Threads    : " + threadCount);
        System.out.println("Max depth  : " + maxDepth);
        System.out.println("Rate limit : " + rateLimitMs + "ms");
        System.out.println("Output     : " + outputFile);
        System.out.println("========================\n");

        CrawlerEngine engine = new CrawlerEngine(
                threadCount, maxDepth, rateLimitMs, timeoutSec, outputFile);
        engine.start(seedUrls);
    }

    private static Properties loadProperties() throws IOException {
        Properties props = new Properties();
        try (InputStream in = Main.class.getClassLoader()
                .getResourceAsStream("crawler.properties")) {
            if (in != null) {
                props.load(in);
            } else {
                System.out.println("[WARN] crawler.properties not found — using defaults.");
            }
        }
        return props;
    }
}
