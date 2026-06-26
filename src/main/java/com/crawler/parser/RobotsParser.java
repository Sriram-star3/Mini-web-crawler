package com.crawler.parser;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fetches and parses robots.txt for a given domain.
 *
 * Results are cached in a ConcurrentHashMap so each domain's robots.txt
 * is only fetched once, even with many concurrent worker threads.
 *
 * Only handles the "User-agent: *" block (wildcard rules).
 * Disallow rules are stored as path prefixes.
 */
public class RobotsParser {

    private static final String USER_AGENT = "*";

    // domain -> list of disallowed path prefixes
    private final ConcurrentHashMap<String, List<String>> cache = new ConcurrentHashMap<>();

    /**
     * Returns true if the crawler is allowed to fetch this URL.
     * If robots.txt cannot be fetched, defaults to allowing the URL.
     */
    public boolean isAllowed(String url) {
        String domain    = extractDomain(url);
        String path      = extractPath(url);
        if (domain == null || path == null) return true;

        List<String> disallowed = cache.computeIfAbsent(domain, this::fetchDisallowedPaths);
        for (String prefix : disallowed) {
            if (path.startsWith(prefix)) return false;
        }
        return true;
    }

    private List<String> fetchDisallowedPaths(String domain) {
        List<String> disallowed = new ArrayList<>();
        String robotsUrl = "https://" + domain + "/robots.txt";
        try {
            URL url = new URL(robotsUrl);
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(url.openStream()))) {

                boolean inWildcardBlock = false;
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (line.isEmpty() || line.startsWith("#")) continue;

                    if (line.toLowerCase().startsWith("user-agent:")) {
                        String agent = line.substring("user-agent:".length()).trim();
                        inWildcardBlock = agent.equals("*");
                    } else if (inWildcardBlock && line.toLowerCase().startsWith("disallow:")) {
                        String path = line.substring("disallow:".length()).trim();
                        if (!path.isEmpty()) {
                            disallowed.add(path);
                        }
                    }
                }
            }
        } catch (IOException e) {
            // robots.txt unreachable — allow everything
        }
        return disallowed;
    }

    private String extractDomain(String url) {
        try { return URI.create(url).getHost(); }
        catch (Exception e) { return null; }
    }

    private String extractPath(String url) {
        try {
            String path = URI.create(url).getPath();
            return path == null || path.isEmpty() ? "/" : path;
        } catch (Exception e) { return null; }
    }
}
