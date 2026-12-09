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
     * Where a general web query goes: the person's own browser, not this app.
     *
     * <p>The app used to answer general queries itself from a search feed. That feed's own notice limits its results to
     * personal, non-commercial reading in an aggregator, which is not a constraint this app may accept on someone
     * else's behalf, so it was removed rather than left behind a switch. A general query now opens in the browser the
     * person already uses, which is what they asked for in the first place.
     */
    public static String browserUrl(String query) {
        return "https://www.google.com/search?q=" + urlEncode(query);
    }

    public Answer search(String query, String site, boolean confirmedByPerson) {
        String q = query == null ? "" : query.trim();
        if (gate == null || !gate.available()) return refuse("", "this edition has no internet access");
        if (!gate.on()) return refuse("", "the internet switch is off");
        if (!confirmedByPerson) return refuse("", "nothing is sent until you confirm the search");
        if (q.isEmpty()) return refuse("", "type what to search for");
        boolean scoped = site != null && !site.trim().isEmpty();
        if (!scoped) return lookups(q);
        String target = siteSearchUrl(site.trim(), q);
        try {
            String html = get(target);
            List<Result> found = fromSitePage(html, site.trim());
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

    /**
     * What the app can answer itself without an engine: Wikipedia for facts and OpenStreetMap for places. Both are
     * official, free and need no key, no account and no subscription.
     */
    Answer lookups(String query) {
        List<Result> out = new ArrayList<Result>();
        String reason = "";
        try {
            out.addAll(wikipedia(query));
        } catch (Exception e) {
            reason = "Wikipedia did not answer";
        }
        try {
            out.addAll(nominatim(query));
        } catch (Exception e) {
            reason = reason.isEmpty() ? "OpenStreetMap did not answer" : reason;
        }
        if (out.isEmpty()) {
            gate.audit("lookup refused: nothing came back from Wikipedia or OpenStreetMap");
            return new Answer(false, "", out, reason.isEmpty() ? "nothing was found for that" : reason);
        }
        gate.audit("lookup returned " + out.size() + " results from Wikipedia and OpenStreetMap");
        return new Answer(true, "", out, "");
    }

    /** Wikipedia's own search, with the line of text it returns for each hit. */
    List<Result> wikipedia(String query) throws Exception {
        String json = get("https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch="
                + urlEncode(query) + "&srlimit=6&format=json");
        return fromWikipedia(json);
    }

    /** Places and addresses, from OpenStreetMap's own service, one request at a time as its policy asks. */
    List<Result> nominatim(String query) throws Exception {
        String json = get("https://nominatim.openstreetmap.org/search?q=" + urlEncode(query) + "&format=json&limit=4");
        return fromNominatim(json);
    }

    /** Reads Wikipedia's search answer: a title, a plain line, and the article's own address. */
    public static List<Result> fromWikipedia(String json) {
        List<Result> out = new ArrayList<Result>();
        // A snippet carries HTML with quoted attributes, so a value runs until an unescaped quote, not the first one.
        java.util.regex.Matcher m = java.util.regex.Pattern
                // The fields are not adjacent in Wikipedia's answer, so the snippet is the next one after the title.
                .compile("\"title\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"(?:(?!\"title\").)*?\"snippet\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"", java.util.regex.Pattern.DOTALL)
                .matcher(json);
        while (m.find() && out.size() < 6) {
            String title = unescape(m.group(1));
            String snippet = InternetLookup.toText(unescape(m.group(2)));
            out.add(new Result(title, "https://en.wikipedia.org/wiki/" + urlEncode(title.replace(' ', '_')), snippet));
        }
        return out;
    }

    /** Undoes the JSON escapes a value carries, so a title with a quote in it is still that title. */
    private static String unescape(String v) {
        return v.replace("\\u003C", "<").replace("\\u003E", ">").replace("\\\"", "\"")
                .replace("\\\\", "\\").replace("\\/", "/");
    }

    /** Reads OpenStreetMap's answer: a display name and the point it belongs to. */
    public static List<Result> fromNominatim(String json) {
        List<Result> out = new ArrayList<Result>();
        // One object per place, and its fields are not in a fixed order, so each object is read on its own.
        for (String chunk : json.split("\\{")) {
            java.util.regex.Matcher name = java.util.regex.Pattern
                    .compile("\"display_name\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(chunk);
            if (!name.find()) continue;
            java.util.regex.Matcher lat = java.util.regex.Pattern.compile("\"lat\"\\s*:\\s*\"([^\"]+)\"").matcher(chunk);
            java.util.regex.Matcher lon = java.util.regex.Pattern.compile("\"lon\"\\s*:\\s*\"([^\"]+)\"").matcher(chunk);
            if (!lat.find() || !lon.find()) continue;
            out.add(new Result(unescape(name.group(1)),
                    "https://www.openstreetmap.org/?mlat=" + lat.group(1) + "&mlon=" + lon.group(1)
                            + "#map=16/" + lat.group(1) + "/" + lon.group(1), "OpenStreetMap"));
            if (out.size() >= 4) break;
        }
        return out;
    }

    /** Opens a page in the person's own browser. Used for a general query, which this app does not answer itself. */
    public boolean openInBrowser(String url) {
        if (gate == null || !gate.available()) return false;
        if (!gate.on()) return false;
        try {
            if (java.awt.Desktop.isDesktopSupported()
                    && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(url));
            } else {
                new ProcessBuilder("xdg-open", url).start();
            }
            gate.audit("opened in the browser: " + hostOf(url));
            return true;
        } catch (Exception e) {
            gate.audit("the browser could not be opened: " + e.getClass().getSimpleName());
            return false;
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
