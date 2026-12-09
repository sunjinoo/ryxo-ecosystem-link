package com.ryxo.ai.net;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;

/**
 * Fetches one page over the person's own connection.
 *
 * <p>No account, no key, no subscription and no proxy: the request goes straight out over whatever connection this
 * machine already has, and nothing identifies the person beyond the ordinary headers a browser sends.
 *
 * <p>The app decides what to look up; the person acts. Every call needs {@code confirmedByPerson} to be true, which
 * only the button handler sets, and the switch must be on. Both are checked here rather than in the panel, so no other
 * caller can send a request quietly.
 */
public final class InternetLookup {

    /** What came back, or why nothing did. */
    public static final class Result {
        public final boolean ok;
        public final String url;
        public final String title;
        public final String text;
        public final String reason;

        private Result(boolean ok, String url, String title, String text, String reason) {
            this.ok = ok;
            this.url = url;
            this.title = title;
            this.text = text;
            this.reason = reason;
        }

        static Result refused(String url, String reason) {
            return new Result(false, url, "", "", reason);
        }

        static Result got(String url, String title, String text) {
            return new Result(true, url, title, text, "");
        }
    }

    private final InternetGate gate;
    private final int maxBytes;

    public InternetLookup(InternetGate gate) {
        this(gate, 2_000_000);
    }

    public InternetLookup(InternetGate gate, int maxBytes) {
        this.gate = gate;
        this.maxBytes = maxBytes;
    }

    public Result fetch(String url, boolean confirmedByPerson) {
        String target = url == null ? "" : url.trim();
        if (gate == null || !gate.available()) return refuse(target, "this edition has no internet access");
        if (!gate.on()) return refuse(target, "the internet switch is off");
        if (!confirmedByPerson) return refuse(target, "nothing is sent until you confirm the request");
        if (!(target.startsWith("http://") || target.startsWith("https://"))) {
            return refuse(target, "only an http or https address can be looked up");
        }
        String host;
        try {
            host = URI.create(target).getHost();
        } catch (Exception e) {
            return refuse(target, "that is not a valid address");
        }
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(15))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(target))
                    .timeout(Duration.ofSeconds(20))
                    .header("User-Agent", "RYXO-AI")
                    .header("Accept", "text/html,text/plain;q=0.9,*/*;q=0.5")
                    .GET()
                    .build();
            HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            byte[] body = response.body() == null ? new byte[0] : response.body();
            if (body.length > maxBytes) {
                byte[] cut = new byte[maxBytes];
                System.arraycopy(body, 0, cut, 0, maxBytes);
                body = cut;
            }
            String raw = new String(body, java.nio.charset.StandardCharsets.UTF_8);
            String text = toText(raw);
            gate.audit("lookup " + host + " answered " + response.statusCode() + ", " + text.length() + " characters kept");
            return Result.got(target, title(raw), text);
        } catch (Exception e) {
            String why = e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
            gate.audit("lookup " + host + " failed: " + why);
            return Result.refused(target, "the request failed: " + why);
        }
    }

    private Result refuse(String url, String reason) {
        if (gate != null) gate.audit("lookup refused: " + reason);
        return Result.refused(url, reason);
    }

    /** The page's title, or an empty string. */
    static String title(String html) {
        if (html == null) return "";
        String lower = html.toLowerCase(Locale.ROOT);
        int open = lower.indexOf("<title");
        if (open < 0) return "";
        int start = html.indexOf('>', open);
        int end = lower.indexOf("</title>", start);
        if (start < 0 || end < 0) return "";
        return decode(html.substring(start + 1, end)).trim();
    }

    /** Readable text: no tags, no scripts, no style blocks, no runs of blank lines. */
    static String toText(String html) {
        if (html == null) return "";
        String s = html.replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?is)<head.*?</head>", " ")
                .replaceAll("(?i)<br\\s*/?>", "\n")
                .replaceAll("(?i)</(p|div|li|tr|h[1-6]|section|article)>", "\n")
                .replaceAll("<[^>]+>", " ");
        s = decode(s);
        s = s.replace('\u00a0', ' ');
        StringBuilder out = new StringBuilder(s.length());
        boolean blank = false;
        for (String line : s.split("\n")) {
            String t = line.replaceAll("[ \\t\\x0B\\f\\r]+", " ").trim();
            if (t.isEmpty()) {
                if (!blank && out.length() > 0) out.append('\n');
                blank = true;
                continue;
            }
            blank = false;
            out.append(t).append('\n');
        }
        return out.toString().trim();
    }

    private static String decode(String s) {
        return s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replace("&apos;", "'");
    }
}
