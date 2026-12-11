import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.Signature;
import java.util.Base64;

/**
 * A reference peer for docs/integration-contract-v1.md.
 *
 * <p>This file imports nothing from RYXO Desktop on purpose: it is written from the document alone, so that a case it
 * passes proves the document is sufficient for somebody building the AI side. If this peer has to be changed to make a
 * case pass, either the document is wrong or the product is.
 *
 * <p>Usage:
 * <pre>
 *   java ReferencePeer serve  --port N --mode MODE --edition infinity --version 2.0.0 [--pubkey-out FILE]
 *   java ReferencePeer drive  --host 127.0.0.1 --port N --session TOKEN --fingerprint HEX --action open-game --target ID
 * </pre>
 *
 * <p>Modes for {@code serve}: {@code happy}, {@code wrong-id}, {@code malformed}, {@code close}, {@code no-record},
 * {@code wrong-version}, {@code untrusted}.
 */
public final class ReferencePeer {

    private static String edition = "infinity";
    private static String version = "2.0.0";
    private static String mode = "happy";
    private static String jarSha = "0".repeat(64);
    private static String commit = "0123456789abcdef0123456789abcdef01234567";

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            System.err.println("usage: ReferencePeer serve|drive ...");
            System.exit(2);
        }
        String command = args[0];
        String port = "";
        String host = "127.0.0.1";
        String session = "";
        String fingerprint = "";
        String profileDir = "";
        String action = "";
        String target = "";
        String pubkeyOut = "";
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--port": port = args[++i]; break;
                case "--host": host = args[++i]; break;
                case "--mode": mode = args[++i]; break;
                case "--edition": edition = args[++i]; break;
                case "--version": version = args[++i]; break;
                case "--session": session = args[++i]; break;
                case "--fingerprint": fingerprint = args[++i]; break;
                case "--profile-dir": profileDir = args[++i]; break;
                case "--action": action = args[++i]; break;
                case "--target": target = args[++i]; break;
                case "--pubkey-out": pubkeyOut = args[++i]; break;
                default: throw new IllegalArgumentException("unknown argument " + args[i]);
            }
        }
        if ("root-hash".equals(command)) {
            // Print the value this peer would put on its pair line for a stated profile directory, so the contract case
            // can compare an independent implementation with the desktop's.
            System.out.println(rootHash(profileDir));
            return;
        }
        if ("drive".equals(command)) {
            drive(host, Integer.parseInt(port), session, fingerprint, action, target, profileDir);
            return;
        }
        serve(Integer.parseInt(port), pubkeyOut);
    }

    // ---------------------------------------------------------------- the AI side: one port, two protocols

    private static void serve(int port, String pubkeyOut) throws Exception {
        KeyPair key = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String publicKey = Base64.getEncoder().encodeToString(key.getPublic().getEncoded());
        if (!pubkeyOut.isBlank()) Files.writeString(Path.of(pubkeyOut), publicKey + "\n");
        // the desktop is told which port to talk to; it is printed so a harness can read it rather than guess
        try (ServerSocket server = new ServerSocket(port, 50, InetAddress.getLoopbackAddress())) {
            System.out.println("reference-peer listening on " + server.getLocalPort());
            System.out.flush();
            while (true) {
                try (Socket client = server.accept()) {
                    handle(client, key, publicKey);
                } catch (Exception e) {
                    // one broken connection is not the peer's problem: the next case gets a fresh one
                }
            }
        }
    }

    private static void handle(Socket client, KeyPair key, String publicKey) throws Exception {
        client.setSoTimeout(5000);
        BufferedReader in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8));
        String first = in.readLine();
        if (first == null) return;
        if (first.startsWith("GET ") || first.startsWith("POST ")) {
            http(client, in, first, key, publicKey);
            return;
        }
        // the line protocol: a session opens with the pair, then carries one question per line until either side stops
        Writer out = new OutputStreamWriter(client.getOutputStream(), StandardCharsets.UTF_8);
        String line = first;
        boolean paired = false;
        while (line != null) {
            String id = field(line, "id");
            String kind = field(line, "kind");
            if ("pair".equals(kind)) {
                out.write(pairAnswer());
                out.write("\n");
                out.flush();
                paired = true;
                line = in.readLine();
                continue;
            }
            if ("close".equals(mode) && paired) return;          // closed mid-session, as a dying peer does
            if ("malformed".equals(mode)) {
                out.write("this is not a json object\n");
                out.flush();
                line = in.readLine();
                continue;
            }
            String echoed = "wrong-id".equals(mode) ? "ask-someone-else" : id;
            out.write("{\"v\":1,\"ok\":true,\"kind\":" + quote(kind) + ",\"id\":" + quote(echoed)
                    + ",\"answer\":\"answer from the reference peer\",\"state\":\"ok\"}\n");
            out.flush();
            line = in.readLine();
        }
    }

    private static String pairAnswer() {
        boolean full = !"no-record".equals(mode);
        return "{\"ok\":true,\"product\":\"RYXO AI\",\"edition\":" + quote(edition)
                + ",\"state\":" + quote(full ? "full" : "off")
                + ",\"control\":true,\"voice\":true,\"reason\":" + quote(full ? "both-infinity" : "record-missing")
                + ",\"audit\":\"reference\"}";
    }

    private static void http(Socket client, BufferedReader in, String requestLine, KeyPair key, String publicKey)
            throws Exception {
        int length = 0;
        String session = "";
        for (String header = in.readLine(); header != null && !header.isBlank(); header = in.readLine()) {
            String lower = header.toLowerCase(java.util.Locale.ROOT);
            if (lower.startsWith("content-length:")) {
                length = Integer.parseInt(header.substring(header.indexOf(':') + 1).trim());
            }
            if (lower.startsWith("x-ryxo-session:")) {
                session = header.substring(header.indexOf(':') + 1).trim();
            }
        }
        for (int i = 0; i < length; i++) in.read();
        String body;
        if (requestLine.startsWith("GET ")) {
            String nonce = "";
            int at = requestLine.indexOf("nonce=");
            if (at >= 0) nonce = requestLine.substring(at + 6).split("[ &]")[0];
            body = "{\"protocol\":" + quote("wrong-protocol".equals(mode) ? "2.0" : "1.0") + ",\"product_id\":\"ryxo-ai\",\"edition\":" + quote(edition)
                    + ",\"session\":" + quote(session) + ",\"nonce\":" + quote(nonce)
                    + ",\"build_sha256\":" + quote(jarSha)
                    + ("no-record".equals(mode) ? "" : ",\"record\":" + record(key, publicKey)) + "}";
        } else {
            body = "{\"ok\":true}";
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        OutputStream out = client.getOutputStream();
        out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: " + bytes.length
                + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        out.write(bytes);
        out.flush();
    }

    /** The record, built and signed the way section 5 says, from this document alone. */
    private static String record(KeyPair key, String publicKey) throws Exception {
        String recordVersion = "wrong-version".equals(mode) ? "9.9.9" : version;
        String body = "{\"product\":\"RYXO Desktop\",\"edition\":" + quote(edition)
                + ",\"version\":" + quote(recordVersion) + ",\"source_commit\":" + quote(commit)
                + ",\"jar_sha256\":" + quote(jarSha) + "}";
        // untrusted: the record advertises one key and is signed with another, which is the one lie a signature catches
        java.security.PrivateKey signingKey = key.getPrivate();
        if ("untrusted".equals(mode)) {
            signingKey = KeyPairGenerator.getInstance("Ed25519").generateKeyPair().getPrivate();
        }
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(signingKey);
        signer.update(body.getBytes(StandardCharsets.UTF_8));
        String signature = Base64.getEncoder().encodeToString(signer.sign());
        return "{\"product\":\"RYXO Desktop\",\"edition\":" + quote(edition) + ",\"version\":" + quote(recordVersion)
                + ",\"source_commit\":" + quote(commit) + ",\"jar_sha256\":" + quote(jarSha)
                + ",\"publicKey\":" + quote(publicKey) + ",\"signature\":" + quote(signature) + "}";
    }

    // ---------------------------------------------------------------- the AI as a client of the desktop

    private static void drive(String host, int port, String session, String fingerprint, String action, String target,
                              String profileDir)
            throws Exception {
        try (Socket socket = new Socket()) {
            socket.connect(new java.net.InetSocketAddress(InetAddress.getByName(host), port), 4000);
            socket.setSoTimeout(5000);
            Writer out = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            out.write("{\"kind\":\"pair\",\"product\":\"RYXO AI\",\"edition\":" + quote(edition)
                    + ",\"session\":" + quote(session) + ",\"fingerprint\":" + quote(fingerprint)
                    + ",\"root_hash\":" + quote(rootHash(profileDir)) + "}\n");
            out.write("{\"kind\":\"control\",\"id\":\"ref-1\",\"action\":" + quote(action)
                    + ",\"target\":" + quote(target) + "}\n");
            out.flush();
            String answer = in.readLine();
            System.out.println(answer == null ? "" : answer);
        }
    }

    // ---------------------------------------------------------------- small helpers, written by hand

    /**
     * The document's root_hash: SHA-256 of the profile folder, normalised and case-folded on Windows, so the folder
     * itself never travels. The AI app sends it on the pair line; a desktop that keeps its profile elsewhere answers
     * with the "same --profile-dir" sentence instead of an ordinary pairing refusal.
     */
    private static String rootHash(String profileDir) throws Exception {
        // The document's rule, adopted from the desktop: a stated root names a PARENT whose data folder is the profile,
        // so --profile-dir=/x means the profile is /x/data. The peer and the desktop hash the same folder for the same
        // flag, which is what makes the comparison mean anything.
        Path dir = profileDir == null || profileDir.isBlank()
                ? Path.of(defaultProfile())
                : Path.of(profileDir).resolve("data");
        String text;
        try {
            text = dir.toRealPath().toString();          // the real folder: a symlinked home is one folder, not two
        } catch (Exception notThere) {
            text = dir.toAbsolutePath().normalize().toString();
        }
        if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) {
            text = text.toLowerCase(java.util.Locale.ROOT);
        }
        StringBuilder b = new StringBuilder();
        for (byte x : MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8))) {
            b.append(String.format("%02x", x));
        }
        return b.toString();
    }

    /**
     * The profile folder this peer keeps its own record in when it is told nothing: the same platform default the
     * document gives the desktop, so a bare peer and a desktop on its default root agree instead of always differing.
     */
    private static String defaultProfile() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            return Path.of(appData == null ? System.getProperty("user.home") : appData, "Ryxo").toString();
        }
        if (os.contains("mac")) {
            return Path.of(System.getProperty("user.home"), "Library", "Application Support", "Ryxo").toString();
        }
        String xdg = System.getenv("XDG_CONFIG_HOME");
        return Path.of(xdg == null ? System.getProperty("user.home") + "/.config" : xdg, "ryxo").toString();
    }

    private static String field(String line, String name) {
        String needle = "\"" + name + "\":\"";
        int at = line.indexOf(needle);
        if (at < 0) return "";
        int from = at + needle.length();
        int to = line.indexOf('"', from);
        return to < 0 ? "" : line.substring(from, to);
    }

    private static String quote(String value) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : (value == null ? "" : value).toCharArray()) {
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }

    static String sha256Hex(byte[] bytes) throws Exception {
        StringBuilder b = new StringBuilder();
        for (byte x : MessageDigest.getInstance("SHA-256").digest(bytes)) b.append(String.format("%02x", x));
        return b.toString();
    }
}
