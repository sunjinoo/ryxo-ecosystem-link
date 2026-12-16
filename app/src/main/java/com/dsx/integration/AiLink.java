package com.dsx.integration;

import com.dsx.core.Json;
import com.dsx.i18n.T;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The desktop half of the RYXO AI link, written against the integration contract v1.
 *
 * <p>The desktop asks and never advertises: nothing here runs until a person presses connect, one request goes out,
 * one answer comes back, and the connection closes. A refusal is an answer: this class never retries a pair with a
 * different edition string, and it never decides the state itself - the AI app decides, and this reads what it said.
 */
public final class AiLink {

    public static final String HOST = "127.0.0.1";

    /** Where the AI app answers. Settable so a stand-in can be aimed at on a real install; loopback by default. */
    private static volatile String peerHost = HOST;
    public static final int PORT = 47211;

    private static volatile int peerPort = PORT;
    /** The contract's line limit: a longer line is refused as malformed by the AI side, so it is never sent. */
    public static final int MAX_LINE = 8192;
    /**
     * How long one answer may take once the pair is granted. A model answering its first question after a cold start
     * can take far longer than a local round trip, and a person who asked a question would rather wait than lose it.
     * Only the answer reads use this: the pair and the control lines keep the short read, because an app that has not
     * answered a pair in ten seconds is not going to.
     */
    public static final int ANSWER_TIMEOUT = 120000;
    /**
     * The fixed string the pair token is derived from. Both apps carry the same 32-byte ecosystem code, so HMAC-SHA256
     * over these exact bytes keyed with that code gives the same hex string on both sides without a new secret.
     */
    public static final String TOKEN_INFO = "ryxo-pair-v1";

    private AiLink() {
    }

    /** What the AI app answered. Fields default to the refused state, so a half-read answer cannot look like a grant. */
    public static final class Answer {
        public boolean ok;
        public String product = "";
        public String edition = "";
        public String state = "off";
        public String reason = "";
        public String audit = "";
        /** The action answer's own word: allowed, needs-confirmation, no-control, no-voice, unknown-kind. */
        public String result = "";
        /** The build the record came from, as the AI's audit line names it: commit/jar-prefix/version. */
        public String build = "";
        public boolean control;
        public boolean voice;

        /** The sentence the person sees for this answer, from the contract's own table. */
        public String sentence() {
            return reasonSentence(reason);
        }

        public String describe() {
            if ("off".equals(state)) return sentence();
            StringBuilder b = new StringBuilder();
            b.append("assisted".equals(state) ? "Connected for this session only." : "Full integration.");
            if (!edition.isBlank()) b.append(" RYXO AI is ").append(edition).append(".");
            b.append(' ').append(sentence());
            if (control) b.append(" Machine control is available in this session.");
            if (voice) b.append(" Lisa can speak in this session.");
            return b.toString().trim();
        }
    }

    /**
     * The refusal and grant sentences, verbatim from section 8 of the contract.
     *
     * <p>Only the ones a person can act on are sentences: update one of the two apps, use an edition that carries the
     * feature, confirm, reconnect. Everything else describes our own plumbing - a record that did not check out, a key
     * that was not pinned - and a person can do nothing with it, so it goes to the log and the card says one short
     * localised sentence. Showing the plumbing on a customer's screen is what the owner's rule forbids.
     */
    public static String reasonSentence(String reason) {
        if (reason == null) return "";
        switch (reason) {
            case "version": return T.t("This version of the desktop link is not one this build understands.");
            case "wrong-product": return notVerifiable("That request did not come from RYXO Desktop.");
            case "unknown-edition": return T.t("That desktop did not say which edition it is, or named one this build does not know.");
            case "desktop-has-no-integration": return T.t("This desktop edition does not include the Integration Manager, so it cannot connect to RYXO AI.");
            case "ai-has-no-bridge": return T.t("This AI edition does not include the desktop bridge.");
            case "pair-capped": return T.t("Connected for this session only. Full integration needs a desktop that carries the integration, with RYXO AI Max or Infinity.");
            case "needs-confirmation": return T.t("That action needs your confirmation before it runs.");
            case "no-control": return T.t("This AI edition cannot operate the machine.");
            case "no-voice": return T.t("This AI edition has no voice, so Lisa cannot speak this answer.");
            case "session-ended": return T.t("The desktop session ended.");
            case "both-infinity": return T.t("RYXO Desktop Infinity and RYXO AI are connected.");
            case "record-missing": return notVerifiable("Full integration needs a signed build record from the desktop, and this build sent none.");
            case "no-pinned-key": return notVerifiable("This AI build has no desktop key pinned, so it cannot check a signed desktop and the pair stays a session.");
            case "fingerprint-not-pinned": return notVerifiable("This AI build does not pin the key that signed that desktop's record.");
            case "signature-invalid": return notVerifiable("The signed build record from the desktop did not check out.");
            case "record-mismatch": return notVerifiable("The signed build record does not match the desktop that sent it.");
            case "allowed": return T.t("RYXO AI allowed the action.");
            case "unknown-kind": return notVerifiable("RYXO AI does not know that kind of request.");
            case "unknown-action": return notVerifiable("RYXO AI does not publish that action, so it refused it.");
            case "target-not-published": return notVerifiable("RYXO AI refused it: the action arrived with no target it recognises.");
            case "malformed": return "";
            default: return "";
        }
    }

    /** The detail a person cannot act on goes to the log; the card says one sentence a person can read in any language. */
    private static String notVerifiable(String detail) {
        com.dsx.core.Log.info("integration: " + detail);
        return T.t("RYXO AI could not verify this request.");
    }

    /** The pair request as exactly one line of JSON. A blank record is left out rather than sent as an empty object. */
    public static String pairRequest(String edition, String recordJson, String scope, String sessionToken) {
        return pairRequest(edition, recordJson, scope, sessionToken, -1);
    }

    /**
     * The pair token: HMAC-SHA256 over {@link #TOKEN_INFO}, keyed with the ecosystem code both apps carry, as lowercase
     * hex. Empty when this build carries no code, because a token nobody can check is worse than none, and the pair
     * line leaves the field out in that case.
     */
    public static String token() {
        byte[] code = EcosystemLink.code();
        if (code == null || code.length == 0) return "";
        try {
            javax.crypto.Mac mac = javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(code, "HmacSHA256"));
            byte[] out = mac.doFinal(TOKEN_INFO.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder(out.length * 2);
            for (byte x : out) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** The pair line, carrying listen_port when this desktop is listening for the AI's own commands. */
    public static String pairRequest(String edition, String recordJson, String scope, String sessionToken,
                                     int listenPort) {
        StringBuilder b = new StringBuilder(160);
        b.append("{\"v\":1");
        b.append(",\"kind\":\"pair\"");
        b.append(",\"product\":\"RYXO Desktop\"");
        b.append(",\"edition\":").append(quote(edition == null ? "" : edition));
        if (recordJson != null && !recordJson.isBlank()) b.append(",\"record\":").append(oneLine(recordJson));
        if (scope != null && !scope.isBlank()) b.append(",\"scope\":").append(quote(scope));
        // The session token travels as "session": the field this product's own listener reads, and the one its refusal
        // wording names. It used to be written here as "nonce", a field the listener never looked at, so the two halves
        // of the same product could not agree on where the token was.
        if (sessionToken != null && !sessionToken.isBlank()) {
            b.append(",\"session\":").append(quote(sessionToken));
        }
        // The token that proves this build carries the ecosystem code. A build with no code leaves the field out rather
        // than sending a token nobody can check, and the AI refuses what it cannot check.
        String token = token();
        if (!token.isEmpty()) b.append(",\"token\":").append(quote(token));
        if (listenPort > 0) b.append(",\"listen_port\":").append(listenPort);
        // The data root this desktop keeps its profile in, as a hash. Two apps started on different roots cannot see
        // each other's pair record, and without this the failure reads as an ordinary pairing refusal. A hash and not
        // the path: the pair line goes out before the peer has proved anything, and the person who needs the sentence
        // already knows both folders. This hashes the root the pair record is actually written under, and it is always
        // sent: it used to hash the --data folder as stated, and to send nothing at all on a default root, so a desktop
        // on its default root and an AI app started with a profile directory could never be told apart. rootPath()
        // computes the folder and never creates it, so nothing here leaves a directory behind.
        String rootName = rootHash(com.dsx.core.AppPaths.rootPath());
        if (!rootName.isBlank()) {
            b.append(",\"root_hash\":").append(quote(rootName));
        }
        b.append('}');
        return b.toString();
    }

    /**
     * One stable name for a data root: the real path when it exists, normalised when it does not, case-folded on
     * Windows, then hashed. Never the path itself.
     *
     * <p>The real path matters: normalize() is lexical, so /tmp/x and /private/tmp/x on macOS, or a home folder
     * reached through a symlink, are the same folder and hashed differently. That told a person their profiles were in
     * different folders when they were in the same one, and sent them to change a setting that was already right. The
     * rule is the same on both sides of the link and in the reference peer.
     */
    public static String rootHash(java.nio.file.Path root) {
        if (root == null) return "";
        String text;
        try {
            text = root.toRealPath().toString();
        } catch (Exception notThere) {
            text = root.toAbsolutePath().normalize().toString();
        }
        if (System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("win")) {
            text = text.toLowerCase(java.util.Locale.ROOT);
        }
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : digest) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            return "";
        }
    }

    public static String quote(String value) {
        StringBuilder b = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else if (c == '\n') b.append("\\n");
            else if (c == '\r') b.append("\\r");
            else if (c == '\t') b.append("\\t");
            else if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
            else b.append(c);
        }
        return b.append('"').toString();
    }

    /**
     * Collapses JSON that a file or a map produced onto one line. The contract allows one object per line and 8 KiB,
     * so a pretty-printed request would be read as a malformed first line and refused.
     */
    public static String oneLine(String json) {
        StringBuilder b = new StringBuilder(json.length());
        boolean inString = false;
        boolean escape = false;
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (inString) {
                b.append(c);
                if (escape) escape = false;
                else if (c == '\\') escape = true;
                else if (c == '"') inString = false;
                continue;
            }
            if (c == '"') { inString = true; b.append(c); continue; }
            if (c == ' ' || c == '\n' || c == '\r' || c == '\t') continue;
            b.append(c);
        }
        return b.toString();
    }

    /** Asks the AI app on this machine. Nothing is retried: one connection, one request, one answer. */
    public static Answer pair(String edition, String recordJson, String scope, String nonce) throws IOException {
        return ask(peerPort, pairRequest(edition, recordJson, scope, nonce));
    }

    /** One request on one connection, on the given port so a test can answer instead of the real app. */
    public static Answer ask(int port, String line) throws IOException {
        if (line == null || line.getBytes(StandardCharsets.UTF_8).length > MAX_LINE) {
            throw new IOException("the request is longer than the " + MAX_LINE + " byte line the contract allows");
        }
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getByName(peerHost), port), 4000);
            socket.setSoTimeout(10000);
            OutputStream out = socket.getOutputStream();
            out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            String answer = in.readLine();
            if (answer == null) throw new IOException("the AI app closed the connection without answering");
            return parse(answer);
        }
    }

    /** Reads the answer line. A line that is not a JSON object is refused as malformed, never read as a grant. */
    public static Answer parse(String line) throws IOException {
        Answer a = new Answer();
        Map<String, Object> m;
        try {
            m = Json.parseObject(line);
        } catch (RuntimeException e) {
            a.ok = false;
            a.state = "off";
            a.reason = "malformed";
            return a;
        }
        a.ok = Json.bool(m, "ok", false);
        a.product = Json.str(m, "product", "");
        a.edition = Json.str(m, "edition", "");
        String state = Json.str(m, "state", "off");
        a.state = state.equals("full") || state.equals("assisted") ? state : "off";
        a.reason = Json.str(m, "reason", a.state.equals("off") ? "malformed" : "");
        a.audit = Json.str(m, "audit", "");
        a.result = Json.str(m, "result", "");
        a.build = Json.str(m, "build", "");
        a.control = Json.bool(m, "control", false);
        a.voice = Json.bool(m, "voice", false);
        return a;
    }

    /**
     * The fingerprint this desktop presents on every line: the SHA-256 of the certificate DER carried in its signed
     * record, which is exactly what {@link BuildRecord#of} stores in {@code fingerprintSha256}. One build therefore has
     * one fingerprint on both sides.
     *
     * <p>N-6: the {@code -Ddsx.fingerprintForm=spki} switch that used to select the key-bytes form is gone. It presented
     * a value the record does not store, which is exactly the mismatch R-09 removed, and a build that can present two
     * different fingerprints for one record is a build whose fingerprint means nothing.
     */
    public static String fingerprintOf(String recordJson) {
        if (recordJson == null || recordJson.isBlank()) return "";
        try {
            java.util.Map<String, Object> m = Json.parseObject(recordJson);
            String key = Json.str(m, "publicKey", "");
            if (key.isBlank()) return "";
            // The record's publicKey is the key's DER: a certificate, or the bare SubjectPublicKeyInfo the publisher
            // keys use. Read it the same way BuildRecord does, so one record has one fingerprint everywhere.
            byte[] certDer = java.util.Base64.getDecoder().decode(key);
            com.dsx.integration.BuildRecord.publicKeyOf(certDer);
            // The record is the stored contract, so the presented value is computed the way the record computes it:
            // the SHA-256 of the certificate DER. A record written before this change keeps verifying, because nothing
            // about the record moved; only the value presented alongside it did.
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            StringBuilder b = new StringBuilder();
            for (byte x : md.digest(certDer)) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /**
     * A session token: 256 bits from the platform's cryptographic random source, one per session, never reused.
     * Contract section 15, condition 1. The listener refuses any call whose token does not match the live session.
     */
    public static String sessionToken() {
        byte[] b = new byte[32];
        new java.security.SecureRandom().nextBytes(b);
        StringBuilder sb = new StringBuilder(64);
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }

    public static String nonce() {
        return String.format("%08x%04x", System.nanoTime() & 0xffffffffL,
                java.util.concurrent.ThreadLocalRandom.current().nextInt(0x10000));
    }

    /** The action line: an id from the closed set this desktop publishes, a target it resolved, and the person's yes. */
    /** The three fields every line after pairing must carry, or the AI refuses that line by name. */
    public static String commonFields(String edition, String fingerprint) {
        StringBuilder b = new StringBuilder(80);
        b.append(",\"edition\":").append(quote(edition == null ? "" : edition));
        b.append(",\"fingerprint\":").append(quote(fingerprint == null ? "" : fingerprint));
        return b.toString();
    }

    public static String actionRequest(String actionId, String target, boolean confirm, String source, String messageId,
                                       String edition, String fingerprint) {
        StringBuilder b = new StringBuilder(160);
        b.append("{\"v\":1");
        b.append(",\"kind\":\"control\"");
        // "id" is the message id the AI echoes; the action itself travels in "action", which is the field the AI reads.
        b.append(",\"id\":").append(quote(messageId == null || messageId.isBlank() ? nonce() : messageId));
        b.append(",\"action\":").append(quote(actionId == null ? "" : actionId));
        b.append(",\"target\":").append(quote(target == null ? "" : target));
        b.append(",\"source\":").append(quote(source == null || source.isBlank() ? "typed" : source));
        b.append(",\"confirm\":").append(confirm);
        b.append(commonFields(edition, fingerprint));
        b.append('}');
        return b.toString();
    }

    /** The one place this class decides where the AI app is. Host from the peer setting, port from the caller. */
    private static InetSocketAddress peerAddress(int port) throws java.net.UnknownHostException {
        return new InetSocketAddress(InetAddress.getByName(peerHost), port);
    }

    /**
     * Points the contract at an address of the caller's choosing, for a stand-in on a real install. Accepted forms
     * are {@code host:port}, a bare {@code host} (the default port is used), and a bracketed IPv6 address with or
     * without a port, {@code [::1]:9999}. Anything else is refused with a sentence rather than half-applied.
     */
    public static void setPeer(String spec) {
        if (spec == null || spec.isBlank()) throw new IllegalArgumentException("the peer address is empty");
        String text = spec.trim();
        String host;
        String portText = "";
        if (text.startsWith("[")) {
            int close = text.indexOf(']');
            if (close < 0) throw new IllegalArgumentException("the peer address is missing its closing bracket: " + text);
            host = text.substring(1, close);
            String rest = text.substring(close + 1);
            if (rest.startsWith(":")) portText = rest.substring(1);
            else if (!rest.isEmpty()) throw new IllegalArgumentException("the peer address has something after the bracket: " + text);
        } else {
            int colon = text.lastIndexOf(':');
            if (colon < 0) {
                host = text;
            } else {
                if (text.indexOf(':') != colon) {
                    throw new IllegalArgumentException("an IPv6 address has to be written in brackets: " + text);
                }
                host = text.substring(0, colon);
                portText = text.substring(colon + 1);
            }
        }
        if (host.isBlank()) throw new IllegalArgumentException("the peer address names no host: " + text);
        int port = PORT;
        if (text.endsWith(":") || text.endsWith("]:")) {
            throw new IllegalArgumentException("the peer address ends with a colon and names no port: " + text);
        }
        if (!portText.isBlank()) {
            try {
                port = Integer.parseInt(portText);
            } catch (NumberFormatException notANumber) {
                throw new IllegalArgumentException("the peer port is not a number: " + portText);
            }
        }
        if (port < 1 || port > 65535) throw new IllegalArgumentException("the peer port is outside 1-65535: " + port);
        setPeer(host, port);
    }

    /** Back to the loopback default. For tests, so a case that passes its own port cannot reach a stale peer host. */
    public static void resetPeer() {
        peerHost = HOST;
        peerPort = PORT;
    }

    /** Points the contract at a host and port of the caller's choosing, for a stand-in on a real install. */
    public static void setPeer(String host, int port) {
        if (host == null || host.isBlank() || port < 1 || port > 65535) return;
        peerHost = host.trim();
        peerPort = port;
    }

    public static String peerHost() {
        return peerHost;
    }

    public static int peerPort() {
        return peerPort;
    }

    /**
     * One open session: the pairing answer, and the actions that may follow on the same connection. The AI app keeps
     * the session open after a pair, so an action is a second line on the same socket rather than a second pairing.
     */
    public static final class Session implements AutoCloseable {
        private final Socket socket;
        private final java.io.Writer out;
        private final BufferedReader in;
        public final Answer answer;
        /** The edition and key-bytes fingerprint this session presents on every line after the pair. */
        private final String edition;
        private final String fingerprint;

        private Session(Socket socket, java.io.Writer out, BufferedReader in, Answer answer,
                        String edition, String fingerprint) {
            this.edition = edition;
            this.fingerprint = fingerprint;
            this.socket = socket;
            this.out = out;
            this.in = in;
            this.answer = answer;
        }

        public static Session open(String edition, String recordJson, String nonce) throws IOException {
            return open(peerPort, edition, recordJson, nonce);
        }

        /** Pairs on the given port and keeps the connection open. A test passes a port of its own. */
        public static Session open(int port, String edition, String recordJson, String nonce) throws IOException {
            return open(port, edition, recordJson, nonce, -1);
        }

        /** Pairs and keeps the connection open, publishing the port this desktop is listening on for the AI's commands. */
        public static Session open(int port, String edition, String recordJson, String nonce, int listenPort)
                throws IOException {
            String line = pairRequest(edition, recordJson, "control", nonce, listenPort);
            if (line.getBytes(StandardCharsets.UTF_8).length > MAX_LINE) {
                throw new IOException("the request is longer than the " + MAX_LINE + " byte line the contract allows");
            }
            Socket socket = new Socket();
            try {
                socket.connect(peerAddress(port), 4000);
                socket.setSoTimeout(10000);
                java.io.Writer out = new java.io.OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8);
                BufferedReader in = new BufferedReader(
                        new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                out.write(line + "\n");
                out.flush();
                String first = in.readLine();
                if (first == null) throw new IOException("the AI app closed the connection without answering");
                String fp = fingerprintOf(recordJson);
                return new Session(socket, out, in, parse(first), edition, fp);
            } catch (IOException e) {
                try { socket.close(); } catch (IOException ignored) { }
                throw e;
            }
        }

        /** True when the pair was granted something: a refused pair has no session for an action to travel on. */
        public boolean usable() {
            return !"off".equals(answer.state);
        }

        /** One action line, one answer line, on this same session. */
        public Answer control(String actionId, String target, boolean confirm, String source) throws IOException {
            String line = actionRequest(actionId, target, confirm, source, nonce(), edition, fingerprint);
            if (line.getBytes(StandardCharsets.UTF_8).length > MAX_LINE) {
                throw new IOException("the action is longer than the " + MAX_LINE + " byte line the contract allows");
            }
            out.write(line + "\n");
            out.flush();
            String reply = in.readLine();
            if (reply == null) throw new IOException("the AI app closed the connection without answering the action");
            return parse(reply);
        }

        /** One question, one answer. A reply whose id is not the one sent is refused rather than shown. */
        public java.util.Map<String, Object> ask(String text) throws IOException {
            String id = "ask-" + nonce();
            String token = AiLink.token();
            String line = "{\"v\":1,\"kind\":\"ask\",\"id\":" + quote(id) + ",\"text\":" + quote(text == null ? "" : text)
                    + (token.isEmpty() ? "" : ",\"token\":" + quote(token))
                    + commonFields(edition, fingerprint) + "}";
            return matched(id, exchange(line));
        }

        /** One thing to read out, one reply carrying audio or the AI's own reason. */
        public java.util.Map<String, Object> speak(String text) throws IOException {
            String id = "speak-" + nonce();
            String line = "{\"v\":1,\"kind\":\"speak\",\"id\":" + quote(id) + ",\"text\":" + quote(text == null ? "" : text)
                    + commonFields(edition, fingerprint) + "}";
            return matched(id, exchange(line));
        }

        /** A reply is only accepted when it echoes the id that was sent; anything else is refused with why=id_mismatch. */
        private java.util.Map<String, Object> matched(String sentId, String reply) {
            java.util.Map<String, Object> m;
            try {
                m = Json.parseObjectStrict(reply);
            } catch (RuntimeException e) {
                return java.util.Map.of("ok", false, "kind", "unreadable", "id", "", "reason", "the reply was not a JSON object");
            }
            String gotId = Json.str(m, "id", "");
            if (!sentId.equals(gotId)) {
                return java.util.Map.of("ok", false, "kind", "id_mismatch", "id", gotId,
                        "reason", "the reply carried id " + gotId + " and the request was " + sentId);
            }
            return m;
        }

        /** One line out and one line back, for the message kinds that are not actions: ask and speak. */
        public String exchange(String line) throws IOException {
            if (line.getBytes(StandardCharsets.UTF_8).length > MAX_LINE) {
                throw new IOException("the request is longer than the " + MAX_LINE + " byte line the contract allows");
            }
            out.write(line + "\n");
            out.flush();
            // The answer is the one read that waits on work rather than on a handshake, so it gets its own timeout and
            // the socket goes back to the short one afterwards for anything else this session sends.
            int previous = socket.getSoTimeout();
            try {
                socket.setSoTimeout(ANSWER_TIMEOUT);
                String reply = in.readLine();
                if (reply == null) throw new IOException("the AI app closed the connection without answering");
                return reply;
            } finally {
                try { socket.setSoTimeout(previous); } catch (IOException ignored) { }
            }
        }

        @Override
        public void close() {
            try { socket.close(); } catch (IOException ignored) { }
        }
    }
}
