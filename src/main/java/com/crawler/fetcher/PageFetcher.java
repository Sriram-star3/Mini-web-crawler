package com.crawler.fetcher;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Fetches raw HTML for a given URL using OkHttp.
 *
 * OkHttpClient is thread-safe and reuses its internal connection pool
 * across all worker threads — create ONE instance and share it.
 *
 * The RateLimiter is called before each request so the calling thread
 * sleeps if the domain was fetched too recently.
 */
public class PageFetcher {

    private static final String USER_AGENT_STRING =
            "MiniWebCrawler/1.0 (+https://github.com/you/mini-web-crawler)";

    private final OkHttpClient client;
    private final RateLimiter  rateLimiter;

    public PageFetcher(RateLimiter rateLimiter, int timeoutSeconds) {
        this.rateLimiter = rateLimiter;
        this.client = new OkHttpClient.Builder()
                .connectTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds,    TimeUnit.SECONDS)
                .writeTimeout(timeoutSeconds,   TimeUnit.SECONDS)
                .followRedirects(true)
                .build();
    }

    /**
     * Fetches the URL and returns its HTML body as a string.
     * Returns null if the request fails or the content-type is not HTML.
     */
    public FetchResult fetch(String url) {
        rateLimiter.waitIfNeeded(url);

        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT_STRING)
                .build();

        long start = System.currentTimeMillis();
        try (Response response = client.newCall(request).execute()) {
            long fetchMs     = System.currentTimeMillis() - start;
            int  statusCode  = response.code();

            if (!response.isSuccessful()) {
                return new FetchResult(null, statusCode, fetchMs, "HTTP " + statusCode);
            }

            String contentType = response.header("Content-Type", "");
            if (contentType == null || !contentType.contains("text/html")) {
                return new FetchResult(null, statusCode, fetchMs, "Non-HTML content-type: " + contentType);
            }

            ResponseBody body = response.body();
            if (body == null) {
                return new FetchResult(null, statusCode, fetchMs, "Empty body");
            }

            return new FetchResult(body.string(), statusCode, fetchMs, null);

        } catch (IOException e) {
            return new FetchResult(null, -1, System.currentTimeMillis() - start, e.getMessage());
        }
    }

    // ----------------------------------------------------------------
    // Inner result holder
    // ----------------------------------------------------------------
    public static class FetchResult {
        public final String html;       // null on failure
        public final int    statusCode; // -1 on network error
        public final long   fetchMs;
        public final String errorMsg;   // null on success

        public FetchResult(String html, int statusCode, long fetchMs, String errorMsg) {
            this.html       = html;
            this.statusCode = statusCode;
            this.fetchMs    = fetchMs;
            this.errorMsg   = errorMsg;
        }

        public boolean isSuccess() {
            return html != null && errorMsg == null;
        }
    }
}
