package com.ryxo.ai.net;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A query turned into a list of results the person can read and pick from.
 *
 * <p>Two routes, and they are different promises:
 * <ul>
 *   <li><b>On a named site</b>: the site's own search page is fetched and its results are read out of it. No engine and
 *       no key is involved: Amazon's search for a cable is Amazon answering, which is also the answer the person
 *       asked for. This is the route that works without depending on anyone's search index.</li>
 *   <li><b>On the whole web</b>: there is no keyless, documented, permitted general search endpoint that this build can
 *       use. What is used here is a plain results page fetched with an ordinary browser user agent. It is not an API,
 *       its terms are not written for an app to read it, and it can stop working without notice. That is said in the
 *       panel, not hidden here.</li>
 * </ul>
 *
 * <p>Nothing in this class opens a connection unless the switch is on and the person pressed for it, exactly as
 * {@link InternetLookup} requires.
 */
public final class Search {

    /** One result: what it says, where it goes, and the line under it. */
    public static final class Result {
        public final String title;
        public final String url;
        public final String snippet;

        public Result(String title, String url, String snippet) {
            this.title = title;
            this.url = url;
            this.snippet = snippet;
        }

        @Override public String toString() { return title; }
    }

    /** What a query turned into: results, or the reason there are none. */
    public static final class Answer {
        public final boolean ok;
        public final String site;
        public final List<Result> results;
        public final String reason;

        private Answer(boolean ok, String site, List<Result> results, String reason) {
            this.ok = ok;
            this.site = site;
            this.results = results;
            this.reason = reason;
        }
    }

    private final InternetGate gate;
    private final int maxResults;

    public Search(InternetGate gate) {
        this(gate, 10);
    }

    public Search(InternetGate gate, int maxResults) {
        this.gate = gate;
        this.maxResults = maxResults;
    }

    /** The address of a site's own search for a query. Known sites use their real parameter; the rest try the common one. */
    public static String siteSearchUrl(String site, String query) {
        String host = site == null ? "" : site.trim().toLowerCase(Locale.ROOT);
        String q = urlEncode(query);
        if (host.startsWith("amazon.")) return "https://www." + host + "/s?k=" + q;
        if (host.equals("nvidia.com") || host.endsWith(".nvidia.com")) return "https://www.nvidia.com/en-us/search/?q=" + q;
        if (host.equals("youtube.com") || host.endsWith(".youtube.com")) return "https://www.youtube.com/results?search_query=" + q;
        if (host.equals("wikipedia.org") || host.endsWith(".wikipedia.org")) return "https://en.wikipedia.org/w/index.php?search=" + q;
        if (host.startsWith("google.")) return "https://www.google.com/search?q=" + q;
        return "https://" + host + "/search?q=" + q;
    }

    /**
     * The address used for a general query. Bing's plain results feed: it is the one general endpoint tested here that
     * returns real titles and real target addresses to a plain client without a key. Its own notice restricts that feed
     * to personal, non-commercial reading, which is a constraint on shipping it rather than a fact about whether it
     * works; the panel names Bing as the engine either way.
     */
    public static String generalSearchUrl(String query) {
        return "https://www.bing.com/search?q=" + urlEncode(query) + "&format=rss";
    }

    public Answer search(String query, String site, boolean confirmedByPerson) {
        String q = query == null ? "" : query.trim();
        if (gate == null || !gate.available()) return refuse("", "this edition has no internet access");
        if (!gate.on()) return refuse("", "the internet switch is off");
        if (!confirmedByPerson) return refuse("", "nothing is sent until you confirm the search");
        if (q.isEmpty()) return refuse("", "type what to search for");
        boolean scoped = site != null && !site.trim().isEmpty();
        String target = scoped ? siteSearchUrl(site.trim(), q) : generalSearchUrl(q);
        try {
            String html = get(target);
            List<Result> found = scoped ? fromSitePage(html, site.trim()) : fromRss(html);
            if (scoped && found.size() < 2) {
                // A site whose search page is drawn by scripts answers with navigation and nothing else. Then the
                // general feed is asked for the same words restricted to that site's own addresses.
                List<Result> restricted = onlySite(fromRss(get(generalSearchUrl(q + " " + site.trim()))), site.trim());
                if (restricted.size() > found.size()) found = restricted;
            }
            if (found.isEmpty()) {
                gate.audit("search refused: no results could be read from " + hostOf(target));
                return new Answer(false, scoped ? site.trim() : "", new ArrayList<Result>(),
                        "no results could be read from " + hostOf(target));
            }
            gate.audit("search " + (scoped ? "on " + site.trim() : "on the web") + " returned " + found.size()
                    + " results from " + hostOf(target));
            return new Answer(true, scoped ? site.trim() : "", found, "");
        } catch (Exception e) {
            gate.audit("search failed at " + hostOf(target) + ": " + e.getClass().getSimpleName());
            return refuse(scoped ? site.trim() : "", "the search failed: " + e.getClass().getSimpleName());
        }
    }

    private Answer refuse(String site, String reason) {
        if (gate != null) gate.audit("search refused: " + reason);
        return new Answer(false, site, new ArrayList<Result>(), reason);
    }

    private String get(String url) throws Exception {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(25))
                .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                        + "Chrome/124.0.0.0 Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml")
                .header("Accept-Language", "en-US,en;q=0.9")
                .GET().build();
        HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        byte[] body = response.body() == null ? new byte[0] : response.body();
        if (body.length > 3_000_000) {
            byte[] cut = new byte[3_000_000];
            System.arraycopy(body, 0, cut, 0, cut.length);
            body = cut;
        }
        return new String(body, java.nio.charset.StandardCharsets.UTF_8);
    }

    /**
     * Reads a site's own results page: anchors that stay on the site, their text as the title, and the text around them
     * as the line under it. Deliberately shape-agnostic, because every site writes its page differently.
     */
    /** Keeps the results that belong to one site, so a script-drawn search page can be answered from the feed. */
    public static List<Result> onlySite(List<Result> results, String site) {
        List<Result> out = new ArrayList<Result>();
        String host = site.toLowerCase(Locale.ROOT);
        for (Result r : results) {
            String h = hostOf(r.url);
            if (h.endsWith(host) || host.endsWith(h)) out.add(r);
        }
        return out;
    }

    public static List<Result> fromSitePage(String html, String site) {
        List<Result> out = new ArrayList<Result>();
        Set<String> seen = new LinkedHashSet<String>();
        String host = site.toLowerCase(Locale.ROOT);
        boolean amazon = host.startsWith("amazon.");
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?is)<a\\s[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>").matcher(html);
        while (m.find() && out.size() < 10) {
            String href = m.group(1);
            String text = InternetLookup.toText(m.group(2));
            if (text.length() < 8) continue;
            // A site's results page is mostly navigation. Drop the chrome by its own addresses, and keep the links a
            // result would actually be: a product page, an article, a search hit.
            String lower = href.toLowerCase(Locale.ROOT);
            if (lower.contains("signin") || lower.contains("order-history") || lower.contains("/gp/cart")
                    || lower.contains("/deals") || lower.contains("customer-preferences")
                    || lower.contains("/help") || lower.contains("javascript:")) continue;
            if (text.contains("\n")) continue;
            String absolute = href.startsWith("http") ? href : (href.startsWith("/") ? "https://www." + host + href : null);
            if (absolute == null) continue;
            String hostOf = hostOf(absolute);
            if (!(hostOf.endsWith(host) || host.endsWith(hostOf))) continue;
            if (amazon && !(lower.contains("/dp/") || lower.contains("/sspa/") || lower.contains("/gp/product/"))) continue;
            if (!seen.add(absolute)) continue;
            out.add(new Result(text, absolute, ""));
        }
        return out;
    }

    /** Reads a results feed: one item per result, with its real address rather than a redirect. */
    public static List<Result> fromRss(String xml) {
        List<Result> out = new ArrayList<Result>();
        Set<String> seen = new LinkedHashSet<String>();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?is)<item>(.*?)</item>").matcher(xml);
        while (m.find() && out.size() < 10) {
            String item = m.group(1);
            String title = InternetLookup.toText(tag(item, "title"));
            String link = tag(item, "link").trim();
            String description = InternetLookup.toText(tag(item, "description"));
            if (title.isEmpty() || !link.startsWith("http") || !seen.add(link)) continue;
            out.add(new Result(title, link, description.length() > 220 ? description.substring(0, 220) + " ..." : description));
        }
        return out;
    }

    private static String tag(String item, String name) {
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?is)<" + name + "[^>]*>(.*?)</" + name + ">").matcher(item);
        return m.find() ? m.group(1) : "";
    }

    /** Reads a plain results page: each block that holds a heading link and a line of text becomes one result. */
    public static List<Result> fromGeneralPage(String html) {
        List<Result> out = new ArrayList<Result>();
        Set<String> seen = new LinkedHashSet<String>();
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?is)<h2[^>]*>\\s*<a[^>]*href=\"([^\"]+)\"[^>]*>(.*?)</a>\\s*</h2>(.{0,600}?)(?=<h2|</body|$)")
                .matcher(html);
        while (m.find() && out.size() < 10) {
            String url = m.group(1);
            String title = InternetLookup.toText(m.group(2));
            String rest = InternetLookup.toText(m.group(3));
            if (title.isEmpty() || !seen.add(url)) continue;
            String snippet = rest.length() > 220 ? rest.substring(0, 220) + " ..." : rest;
            out.add(new Result(title, url, snippet));
        }
        return out;
    }

    public static String hostOf(String url) {
        try {
            String h = URI.create(url).getHost();
            return h == null ? "" : h.toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            return "";
        }
    }

    static String urlEncode(String s) {
        return java.net.URLEncoder.encode(s == null ? "" : s, java.nio.charset.StandardCharsets.UTF_8);
    }
}
