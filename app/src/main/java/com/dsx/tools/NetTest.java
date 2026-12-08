package com.dsx.tools;

import com.dsx.net.Net;
import com.sun.net.httpserver.HttpServer;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/** Checks the transport layer without touching the real internet: a local server stands in for the network. */
public final class NetTest {
    private static int checks;
    private static int failed;

    public static void main(String[] a) throws Exception {
        // proxy parsing
        Net.ProxyConfig p = Net.parse("http://proxy.example:3128", "test", "localhost, 127.0.0.1");
        check("host is read", p.host.equals("proxy.example"));
        check("port is read", p.port == 3128);
        check("bypass list is read", p.bypass.size() == 2);
        check("credentials in the url are dropped", Net.parse("http://user:pass@h:8080", "t", "").host.equals("h"));
        check("a bare host gets the http default port", Net.parse("proxy.example", "t", "").port == 8080);
        check("a socks url gets the socks default port", Net.parse("socks://proxy.example", "t", "").port == 1080);
        check("empty means no proxy", !Net.parse("", "t", "").present());
        Net.ProxyConfig fromEnv = Net.fromEnvironment(Map.of("HTTPS_PROXY", "http://p:9", "NO_PROXY", "corp.example"));
        check("the environment proxy is used", fromEnv.host.equals("p") && fromEnv.port == 9);
        check("https wins over http", Net.fromEnvironment(Map.of("HTTPS_PROXY", "https://a:1", "HTTP_PROXY", "http://b:2")).host.equals("a"));
        check("no variables means no proxy", !Net.fromEnvironment(Map.of()).present());

        // failure classification
        check("a bad name is a dns failure", Net.classify(new java.net.UnknownHostException("x")).kind == Net.Kind.DNS);
        check("a refused connection says so", Net.classify(new java.net.ConnectException("Connection refused")).kind == Net.Kind.REFUSED);
        check("a timeout says so", Net.classify(new java.net.http.HttpTimeoutException("t")).kind == Net.Kind.TIMEOUT);
        check("a tls problem says so", Net.classify(new javax.net.ssl.SSLHandshakeException("bad")).kind == Net.Kind.TLS);
        check("a wrapped cause is unwrapped", Net.classify(new RuntimeException(new java.net.UnknownHostException("x"))).kind == Net.Kind.DNS);

        // a real download against a local server
        byte[] payload = "ryxo-transport-check".repeat(500).getBytes();
        StringBuilder sha = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(payload)) sha.append(String.format("%02x", b));
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", ex -> { ex.sendResponseHeaders(200, payload.length); ex.getResponseBody().write(payload); ex.close(); });
        server.createContext("/missing", ex -> { ex.sendResponseHeaders(404, -1); ex.close(); });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        Path dir = Files.createTempDirectory("nettest");

        AtomicLong last = new AtomicLong();
        String err = Net.download(URI.create(base + "/ok"), dir.resolve("good.bin"), payload.length, sha.toString(),
                (got, total) -> last.set(got));
        check("a matching download succeeds", err.isEmpty());
        check("the file is in place with the right size", Files.size(dir.resolve("good.bin")) == payload.length);
        check("progress was reported", last.get() == payload.length);
        check("no part file is left behind", !Files.exists(dir.resolve("good.bin.part")));

        String wrong = Net.download(URI.create(base + "/ok"), dir.resolve("bad.bin"), payload.length,
                "0000000000000000000000000000000000000000000000000000000000000000", null);
        check("a wrong checksum is refused", wrong.contains("checksum"));
        check("a refused file is not left on disk", !Files.exists(dir.resolve("bad.bin")));

        String sizeErr = Net.download(URI.create(base + "/ok"), dir.resolve("size.bin"), payload.length + 5, sha.toString(), null);
        check("a wrong size is refused", sizeErr.contains("bytes"));

        String notFound = Net.download(URI.create(base + "/missing"), dir.resolve("nf.bin"), 0, "", null);
        check("a 404 is reported as an http failure", notFound.contains("404"));

        Net.Check c = Net.check(URI.create(base + "/ok"));
        check("a reachable endpoint is reported reachable", c.ok);
        Net.Check bad = Net.check(URI.create("http://127.0.0.1:1/nothing"));
        check("an unreachable endpoint carries a reason", !bad.ok && !bad.summary().isEmpty());

        // a set of files, verified part by part
        byte[] p1 = "part-one".repeat(100).getBytes();
        byte[] p2 = "part-two".repeat(200).getBytes();
        byte[] p3 = "part-three".repeat(300).getBytes();
        server.createContext("/s1", ex -> { ex.sendResponseHeaders(200, p1.length); ex.getResponseBody().write(p1); ex.close(); });
        server.createContext("/s2", ex -> { ex.sendResponseHeaders(200, p2.length); ex.getResponseBody().write(p2); ex.close(); });
        server.createContext("/s3", ex -> { ex.sendResponseHeaders(200, p3.length); ex.getResponseBody().write(p3); ex.close(); });
        Path setDir = Files.createTempDirectory("nettest-set");
        java.util.List<com.dsx.ai.llm.EngineManifest.Part> parts = java.util.List.of(
                new com.dsx.ai.llm.EngineManifest.Part("s1.gguf", p1.length, sha(p1), base + "/s1"),
                new com.dsx.ai.llm.EngineManifest.Part("s2.gguf", p2.length, sha(p2), base + "/s2"),
                new com.dsx.ai.llm.EngineManifest.Part("s3.gguf", p3.length, sha(p3), base + "/s3"));
        AtomicLong setProgress = new AtomicLong();
        String setErr = Net.downloadSet(parts, setDir, (got, total) -> setProgress.set(got));
        check("a set of files downloads when every part matches", setErr.isEmpty());
        check("every part is on disk", Files.exists(setDir.resolve("s1.gguf")) && Files.exists(setDir.resolve("s3.gguf")));
        check("progress covers the whole set", setProgress.get() == p1.length + p2.length + p3.length);

        Path badDir = Files.createTempDirectory("nettest-set-bad");
        java.util.List<com.dsx.ai.llm.EngineManifest.Part> badParts = java.util.List.of(
                new com.dsx.ai.llm.EngineManifest.Part("s1.gguf", p1.length, sha(p1), base + "/s1"),
                new com.dsx.ai.llm.EngineManifest.Part("s2.gguf", p2.length, sha(p3), base + "/s2"));
        String badSet = Net.downloadSet(badParts, badDir, null);
        check("a set with one bad part is refused and names the part", badSet.startsWith("s2.gguf") && badSet.contains("checksum"));

        server.stop(0);
        System.out.println("NetTest: " + checks + " checks, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static String sha(byte[] data) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) sb.append(String.format("%02x", b));
        return sb.toString();
    }

    private static void check(String what, boolean ok) {
        checks++;
        if (!ok) { failed++; System.out.println("FAIL " + what); }
    }
}
