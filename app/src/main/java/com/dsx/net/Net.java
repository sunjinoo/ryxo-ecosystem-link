package com.dsx.net;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The one place that talks to the internet, so a component never has to guess why a request failed.
 *
 * <p>Three things it does that a bare HttpClient does not:
 * <ul>
 *   <li>it reads the proxy the machine is actually configured to use, from the environment, from the Windows
 *       registry, or from GNOME, instead of ignoring it and timing out;</li>
 *   <li>it turns a failure into a reason a person can read - name not resolved, refused, timed out, TLS,
 *       proxy, or an HTTP status - rather than a boolean;</li>
 *   <li>it downloads to a temporary file and only moves it into place once the size and the SHA-256 match
 *       what the catalogue published.</li>
 * </ul>
 */
public final class Net {

    private Net() { }

    /** Why a request failed, in the words the interface shows. */
    public static final class Failure {
        public final Kind kind;
        public final String detail;
        public Failure(Kind kind, String detail) { this.kind = kind; this.detail = detail == null ? "" : detail; }
        @Override public String toString() { return kind.label + (detail.isEmpty() ? "" : ": " + detail); }
    }

    public enum Kind {
        DNS("the name did not resolve"),
        REFUSED("the connection was refused"),
        TIMEOUT("the connection timed out"),
        TLS("the secure connection could not be established"),
        PROXY("the proxy refused or could not be reached"),
        HTTP("the server answered with an error"),
        OFFLINE("this machine reports no network"),
        VERIFY("the downloaded file did not match its published size or checksum"),
        OTHER("the request failed");
        public final String label;
        Kind(String label) { this.label = label; }
    }

    /** Turns an exception into a reason. Kept static and separate so it can be tested without a network. */
    public static Failure classify(Throwable t) {
        Throwable e = t;
        while (e != null) {
            String m = e.getMessage() == null ? "" : e.getMessage().toLowerCase(Locale.ROOT);
            if (e instanceof java.net.UnknownHostException) return new Failure(Kind.DNS, e.getMessage());
            if (e instanceof java.net.ConnectException) {
                return new Failure(m.contains("refused") ? Kind.REFUSED : Kind.OTHER, e.getMessage());
            }
            if (e instanceof java.net.http.HttpTimeoutException || e instanceof java.net.SocketTimeoutException) {
                return new Failure(Kind.TIMEOUT, e.getMessage());
            }
            if (e instanceof javax.net.ssl.SSLException) return new Failure(Kind.TLS, e.getMessage());
            if (e instanceof java.io.IOException && m.contains("proxy")) return new Failure(Kind.PROXY, e.getMessage());
            e = e.getCause();
        }
        return new Failure(Kind.OTHER, t == null ? "" : t.toString());
    }

    /** A proxy the machine is configured to use, or none. */
    public static final class ProxyConfig {
        public final String host;
        public final int port;
        public final List<String> bypass;
        public final String source;
        public ProxyConfig(String host, int port, List<String> bypass, String source) {
            this.host = host == null ? "" : host;
            this.port = port;
            this.bypass = bypass == null ? List.of() : bypass;
            this.source = source == null ? "" : source;
        }
        public boolean present() { return !host.isEmpty() && port > 0; }
        @Override public String toString() { return present() ? host + ":" + port + " (" + source + ")" : "none"; }
    }

    /** Reads the proxy from the environment first, then the platform's own settings. */
    public static ProxyConfig proxy() {
        ProxyConfig env = fromEnvironment(System.getenv());
        if (env.present()) return env;
        if (isWindows()) {
            ProxyConfig win = fromWindowsRegistry();
            if (win.present()) return win;
        }
        if (isLinux()) {
            ProxyConfig gnome = fromGnome();
            if (gnome.present()) return gnome;
        }
        return new ProxyConfig("", 0, List.of(), "none");
    }

    /** The environment form, parsed on its own so a test can feed it a map. */
    public static ProxyConfig fromEnvironment(Map<String, String> env) {
        for (String key : new String[]{"HTTPS_PROXY", "https_proxy", "HTTP_PROXY", "http_proxy"}) {
            String v = env.get(key);
            if (v == null || v.isBlank()) continue;
            String bypass = env.getOrDefault("NO_PROXY", env.getOrDefault("no_proxy", ""));
            ProxyConfig p = parse(v, key.toLowerCase(Locale.ROOT) + " variable", bypass);
            if (p.present()) return p;
        }
        return new ProxyConfig("", 0, List.of(), "none");
    }

    /** Parses http://host:port, host:port, or a bare host with the usual default port. */
    public static ProxyConfig parse(String value, String source, String bypass) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) return new ProxyConfig("", 0, List.of(), source);
        int at = v.lastIndexOf('@');
        if (at >= 0) v = v.substring(at + 1);
        String scheme = "";
        int sep = v.indexOf("://");
        if (sep > 0) { scheme = v.substring(0, sep).toLowerCase(Locale.ROOT); v = v.substring(sep + 3); }
        String host = v;
        int port = "socks".equals(scheme) ? 1080 : 8080;
        int colon = v.lastIndexOf(':');
        if (colon > 0) {
            host = v.substring(0, colon);
            try { port = Integer.parseInt(v.substring(colon + 1).trim()); } catch (NumberFormatException ignored) { }
        }
        List<String> list = new ArrayList<>();
        if (bypass != null) for (String b : bypass.split(",")) if (!b.isBlank()) list.add(b.trim());
        return new ProxyConfig(host, port, list, source);
    }

    private static boolean isWindows() { return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"); }
    private static boolean isLinux() { return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux"); }

    /** The Windows internet settings, read from the registry the way the system stores them. */
    static ProxyConfig fromWindowsRegistry() {
        try {
            Process p = new ProcessBuilder("reg", "query",
                    "HKCU\\Software\\Microsoft\\Windows\\CurrentVersion\\Internet Settings").redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes());
            p.waitFor();
            boolean enabled = out.contains("ProxyEnable") && out.matches("(?s).*ProxyEnable\\s+REG_DWORD\\s+0x1.*");
            String server = null;
            for (String line : out.split("\\R")) {
                if (line.contains("ProxyServer")) {
                    String[] parts = line.trim().split("\\s+", 3);
                    if (parts.length == 3) server = parts[2];
                }
            }
            if (!enabled || server == null || server.isBlank()) return new ProxyConfig("", 0, List.of(), "windows registry");
            // "http=host:port;https=host:port" is the usual shape; a bare host:port covers both.
            String value = server.contains("=") ? server.split(";")[0].split("=")[1] : server;
            return parse(value, "windows registry", "");
        } catch (Exception e) {
            return new ProxyConfig("", 0, List.of(), "windows registry unreadable");
        }
    }

    static ProxyConfig fromGnome() {
        try {
            Process p = new ProcessBuilder("gsettings", "get", "org.gnome.system.proxy", "mode")
                    .redirectErrorStream(true).start();
            String mode = new String(p.getInputStream().readAllBytes()).trim();
            p.waitFor();
            if (!mode.contains("manual")) return new ProxyConfig("", 0, List.of(), "gnome");
            Process h = new ProcessBuilder("gsettings", "get", "org.gnome.system.proxy.http", "host")
                    .redirectErrorStream(true).start();
            String host = new String(h.getInputStream().readAllBytes()).trim().replace("'", "");
            h.waitFor();
            Process po = new ProcessBuilder("gsettings", "get", "org.gnome.system.proxy.http", "port")
                    .redirectErrorStream(true).start();
            String port = new String(po.getInputStream().readAllBytes()).trim();
            po.waitFor();
            if (host.isEmpty()) return new ProxyConfig("", 0, List.of(), "gnome");
            return new ProxyConfig(host, Integer.parseInt(port), List.of(), "gnome");
        } catch (Exception e) {
            return new ProxyConfig("", 0, List.of(), "gnome unreadable");
        }
    }

    /** A client that uses the machine's proxy when there is one. */
    public static HttpClient client(Duration connectTimeout) {
        HttpClient.Builder b = HttpClient.newBuilder()
                .connectTimeout(connectTimeout == null ? Duration.ofSeconds(15) : connectTimeout)
                .followRedirects(HttpClient.Redirect.NORMAL);
        ProxyConfig p = proxy();
        if (p.present()) {
            b.proxy(new ProxySelector() {
                @Override public List<Proxy> select(URI uri) {
                    for (String b : p.bypass) {
                        String host = uri.getHost() == null ? "" : uri.getHost();
                        if (!b.isEmpty() && host.endsWith(b.replace("*.", ""))) return List.of(Proxy.NO_PROXY);
                    }
                    return List.of(new Proxy(Proxy.Type.HTTP, new InetSocketAddress(p.host, p.port)));
                }
                @Override public void connectFailed(URI uri, SocketAddress sa, IOException ioe) { }
            });
        }
        return b.build();
    }

    /** The result of asking the network whether it is there, with the reason when it is not. */
    public static final class Check {
        public final boolean ok;
        public final Failure failure;
        public final long millis;
        public Check(boolean ok, Failure failure, long millis) { this.ok = ok; this.failure = failure; this.millis = millis; }
        public String summary() {
            return ok ? "reachable in " + millis + " ms" : failure.toString();
        }
    }

    /** Asks a small, well-known endpoint whether this machine can reach the internet, and why not. */
    public static Check check(URI uri) {
        long t0 = System.currentTimeMillis();
        try {
            HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8))
                    .header("User-Agent", "RYXO").GET().build();
            HttpResponse<Void> res = client(Duration.ofSeconds(8)).send(req, HttpResponse.BodyHandlers.discarding());
            long ms = System.currentTimeMillis() - t0;
            if (res.statusCode() >= 200 && res.statusCode() < 400) return new Check(true, null, ms);
            return new Check(false, new Failure(Kind.HTTP, "HTTP " + res.statusCode()), ms);
        } catch (Exception e) {
            return new Check(false, classify(e), System.currentTimeMillis() - t0);
        }
    }

    /** Progress of a download, in bytes, so a component can show it instead of a frozen window. */
    public interface Progress { void at(long received, long total); }

    /**
     * Downloads to a temporary file, checks the size and the SHA-256 against the published values, and only
     * then moves it into place. A file that does not match is deleted and the caller gets the reason.
     */
    /** Downloads a set of files, verifying each against its own published size and checksum, as one progress run. */
    public static String downloadSet(java.util.List<com.dsx.ai.llm.EngineManifest.Part> parts, Path dir, Progress progress) {
        long sum = 0;
        for (com.dsx.ai.llm.EngineManifest.Part p : parts) sum += p.bytes;
        final long total = sum;
        long base = 0;
        for (com.dsx.ai.llm.EngineManifest.Part p : parts) {
            final long start = base;
            String err = download(URI.create(p.url), dir.resolve(p.name), p.bytes, p.sha256,
                    progress == null ? null : (got, ignored) -> progress.at(start + got, total));
            if (!err.isEmpty()) return p.name + ": " + err;
            base += p.bytes;
        }
        return "";
    }

    public static String download(URI uri, Path target, long expectedSize, String expectedSha256, Progress progress) {
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(target.getFileName() + ".part");
            HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(30))
                    .header("User-Agent", "RYXO").GET().build();
            HttpResponse<InputStream> res = client(Duration.ofSeconds(20)).send(req, HttpResponse.BodyHandlers.ofInputStream());
            if (res.statusCode() != 200) return new Failure(Kind.HTTP, "HTTP " + res.statusCode()).toString();
            long total = res.headers().firstValueAsLong("content-length").orElse(expectedSize);
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long got = 0;
            try (InputStream in = res.body(); var out = Files.newOutputStream(tmp)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                    md.update(buf, 0, n);
                    got += n;
                    if (progress != null) progress.at(got, total);
                }
            }
            if (expectedSize > 0 && got != expectedSize) {
                Files.deleteIfExists(tmp);
                return new Failure(Kind.VERIFY, "expected " + expectedSize + " bytes, received " + got).toString();
            }
            if (expectedSha256 != null && !expectedSha256.isBlank()) {
                StringBuilder sb = new StringBuilder();
                for (byte b : md.digest()) sb.append(String.format("%02x", b));
                if (!sb.toString().equalsIgnoreCase(expectedSha256.trim())) {
                    Files.deleteIfExists(tmp);
                    return new Failure(Kind.VERIFY, "the checksum did not match").toString();
                }
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            return "";
        } catch (Exception e) {
            return classify(e).toString();
        }
    }
}
