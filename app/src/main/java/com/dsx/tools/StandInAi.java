package com.dsx.tools;

import com.dsx.core.Json;
import com.dsx.pkg.PublisherKeys;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * A stand-in RYXO AI for the tests: it answers the hello/accept exchange the way the AI app is specified to.
 *
 * <p>Every test that wants a proved session runs a real exchange against this, rather than being handed a proof. That is
 * the point: there is no other way to record a proof, so a test cannot demonstrate a bypass by calling one.
 *
 * <p>{@link #trust(String...)} is what makes an identity publisher-signed for a test: it writes the public keys of the
 * given records to a file and points {@code -Ddsx.trustedKeysFile} at it, which is the same door an operator with their
 * own signing key uses. In a shipped build that property is unset and only the official key is trusted.
 */
public final class StandInAi implements AutoCloseable {

    private final HttpServer server;
    private final String record;
    private final String edition;
    private final String jarHash;
    private final boolean acceptOk;

    public StandInAi(String record, String edition, boolean acceptOk) throws Exception {
        this.record = record;
        this.edition = edition;
        this.acceptOk = acceptOk;
        Map<String, Object> m = Json.parseObject(record);
        String hash = Json.str(m, "jar_sha256", "");
        this.jarHash = hash.matches("[0-9a-f]{64}") ? hash : "0".repeat(64);
        this.server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/integration/v1/hello", this::hello);
        server.createContext("/integration/v1/accept", exchange ->
                reply(exchange, acceptOk ? 200 : 500, acceptOk ? "{\"ok\":true}" : "{\"ok\":false}"));
        server.start();
    }

    private void hello(HttpExchange exchange) throws java.io.IOException {
        String nonce = query(exchange.getRequestURI().getQuery(), "nonce");
        String session = exchange.getRequestHeaders().getFirst("X-Ryxo-Session");
        String body = "{\"protocol\":\"1.0\",\"product_id\":\"ryxo-ai\",\"edition\":\"" + edition + "\""
                + ",\"session\":\"" + (session == null ? "" : session) + "\",\"nonce\":\"" + nonce + "\""
                + ",\"build_sha256\":\"" + jarHash + "\",\"record\":" + record + "}";
        reply(exchange, 200, body);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    /** Makes the given records' keys trusted for this process, the way an operator's own signing key would be. */
    public static void trust(String... recordJson) throws Exception {
        StringBuilder b = new StringBuilder();
        for (String one : recordJson) {
            // the trusted list holds public keys; the record carries a certificate, so the key inside it is what goes in
            // the fingerprint of the identity certificate, which is the form this build trusts for a self-signed record
            byte[] der = java.util.Base64.getDecoder().decode(Json.str(Json.parseObject(one), "publicKey", ""));
            b.append(com.dsx.integration.BuildRecord.sha256(der)).append('\n');
        }
        Path file = Files.createTempFile("ryxo-trusted-keys", ".txt");
        Files.writeString(file, b.toString(), StandardCharsets.UTF_8);
        System.setProperty("dsx.trustedKeysFile", file.toString());
        PublisherKeys.reload();
    }

    private static String query(String query, String name) {
        if (query == null) return "";
        for (String part : query.split("&")) {
            int eq = part.indexOf('=');
            if (eq > 0 && part.substring(0, eq).equals(name)) return part.substring(eq + 1);
        }
        return "";
    }

    private static void reply(HttpExchange exchange, int status, String body) throws java.io.IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
