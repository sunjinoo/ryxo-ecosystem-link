package com.dsx.integration;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The ecosystem linking code: how the RYXO apps recognise each other as one family.
 *
 * <p>Membership, not authority. A linked peer never raises a pair's state and never grants control; the signed record
 * and its pinned fingerprint remain the only thing that does. What this class answers is "is that app one of ours",
 * by reading a file the peer wrote and opening it with the same code this build carries.
 *
 * <p>An app without the code sees nothing: it cannot open the file, cannot learn the code from it, and cannot forge
 * one, because the key is derived from the code itself.
 */
public final class EcosystemLink {

    public static final String FILE_NAME = "ecosystem.link";
    public static final String INFO = "ryxo-link-v1:";
    /** The format this build writes: a key stretched from the code, never the code itself as the key. */
    public static final int VERSION = 2;
    /** The format builds before this one wrote. Still opened, so an existing entry file never locks an install out. */
    public static final int LEGACY_VERSION = 1;
    public static final String KDF = "PBKDF2-HMAC-SHA256";
    /**
     * R-10: how many times the code is stretched before it becomes a key. One entry file used to be an offline oracle
     * at one AES-GCM tag check per guess; at this count each guess costs a real derivation, so a short code is a slow
     * attack instead of a free one. The count travels in the file, so a file written here opens with the count it was
     * written with even after this default changes.
     */
    public static final int ITERATIONS = 200_000;
    /** The shortest code a build should ship: 128 bits. Short codes still open, and are reported instead. */
    public static final int MIN_CODE_BYTES = 16;

    /**
     * Derived keys by app and salt, so the sync that reads the same few files on every page build stretches once per
     * file rather than once per read. Bounded: sixteen entries is more files than one desktop has.
     */
    private static final Map<String, byte[]> KEYS = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, byte[]> eldest) {
                    return size() > 16;
                }
            });

    private EcosystemLink() {
    }

    /** What a peer's file turned out to be. */
    public static final class Peer {
        public final String app;
        public final String edition;
        public final boolean linked;
        public final String problem;

        Peer(String app, String edition, boolean linked, String problem) {
            this.app = app;
            this.edition = edition;
            this.linked = linked;
            this.problem = problem;
        }
    }

    /** This app's own file, in this app's settings folder. */
    public static Path ownFile() {
        return AppPaths.root().resolve("link").resolve(FILE_NAME);
    }

    /** Another app's file, in that app's settings folder. Never written here, only read. */
    public static Path peerFile(String app) {
        // a run with its own data root keeps the other app's file inside that root too, so a proof run never reads the
        // pairing an installed app is using
        Path stated = AppPaths.portableRoot();
        if (stated != null) return sharedDir().resolve("peers").resolve(app).resolve("link").resolve(FILE_NAME);
        String base = System.getenv("XDG_DATA_HOME");
        Path root = (base == null || base.isBlank())
                ? Paths.get(System.getProperty("user.home"), ".local", "share")
                : Paths.get(base);
        return root.resolve(app).resolve("link").resolve(FILE_NAME);
    }

    /** The code this build carries: a property, a provisioned file, or the packaged resource. Null when it has none. */
    public static byte[] code() {
        String prop = com.dsx.core.BuildFlags.testProperty("dsx.ecosystemCode", "");
        if (!prop.isBlank()) {
            // A malformed property is "no code", the same answer the provisioned file and the packaged resource give,
            // rather than an exception thrown out of sync(), read() and write() by a bad -D flag.
            try {
                return Base64.getDecoder().decode(prop.trim());
            } catch (IllegalArgumentException bad) {
                return null;
            }
        }
        Path provisioned = AppPaths.root().resolve("ecosystem-code.txt");
        try {
            if (Files.isRegularFile(provisioned)) {
                return Base64.getDecoder().decode(Files.readString(provisioned).trim());
            }
        } catch (Exception ignored) {
            // fall through to the packaged resource
        }
        try (InputStream in = EcosystemLink.class.getResourceAsStream("/ecosystem-code.txt")) {
            if (in != null) return Base64.getDecoder().decode(new String(in.readAllBytes(), StandardCharsets.UTF_8).trim());
        } catch (Exception ignored) {
            // no code
        }
        return null;
    }

    /** The shared directory both apps write to: not inside either app's settings folder, because both use it. */
    public static Path sharedDir() {
        String override = com.dsx.core.BuildFlags.testProperty("dsx.sharedDir", "");
        if (!override.isBlank()) return Paths.get(override);
        // A run started with its own data root (--data, --profile-dir) keeps the pair record, the entries and the
        // shared files inside that root. Without this the flag moved the settings, the logs, the vault and the AI pin
        // and left the pair record in the installed location, shared with whatever the person has installed.
        Path stated = AppPaths.portableRoot();
        if (stated != null) return AppPaths.root().resolve("ecosystem");
        String base = System.getenv("XDG_DATA_HOME");
        Path root = (base == null || base.isBlank())
                ? Paths.get(System.getProperty("user.home"), ".local", "share")
                : Paths.get(base);
        return root.resolve("ryxo-ecosystem");
    }

    /** An app's entry in the shared directory. An app writes only its own. */
    public static Path entry(String app) {
        return sharedDir().resolve("link").resolve(app + ".link");
    }

    /** The pair record, written once both entries open under the same code. */
    public static Path pairFile() {
        return sharedDir().resolve("pair.json");
    }

    /** What belongs to the pair rather than to either app. */
    public static Path sharedFiles() {
        return sharedDir().resolve("shared");
    }

    /** A linked pair as this app sees it. */
    public static final class Pair {
        public final String id;
        public final String[] apps;
        public final boolean linked;
        public final String problem;

        Pair(String id, String[] apps, boolean linked, String problem) {
            this.id = id;
            this.apps = apps;
            this.linked = linked;
            this.problem = problem;
        }
    }

    /**
     * Writes this app's entry, then links: if a peer entry opens under the same code, the pair record is written (or
     * kept), and if it does not - the peer is gone, or the code rotated - the pair record is pruned and the state is
     * no link. Returns what the shared directory says after the call.
     */
    public static Pair sync(String app, String edition, String version) {
        byte[] code = code();
        if (code == null) return new Pair("", new String[0], false, "this build carries no code");
        try {
            Path mine = entry(app);
            if (writeTo(mine, app, edition) == null) return new Pair("", new String[0], false, "entry not written");
            Files.createDirectories(sharedFiles());
            java.util.List<String[]> peers = new java.util.ArrayList<String[]>();
            java.util.List<String[]> stale = new java.util.ArrayList<String[]>();
            Path linkDir = mine.getParent();
            if (linkDir != null && Files.isDirectory(linkDir)) {
                try (java.util.stream.Stream<Path> s = Files.list(linkDir)) {
                    for (Path f : (Iterable<Path>) s::iterator) {
                        if (!f.getFileName().toString().endsWith(".link")) continue;
                        if (f.equals(mine)) continue;
                        Peer p = read(f);
                        if (p.linked) peers.add(new String[]{p.app, p.edition});
                        else stale.add(new String[]{f.getFileName().toString(), p.problem});
                    }
                }
            }
            // R-10, cross-version: a record this build cannot open is kept, not deleted. Deleting it is what turned
            // "this build does not know that format" into "this pairing is gone", and it is the file an older build
            // deletes in turn, so one build that cannot read it would destroy a pairing both sides still hold. It is
            // replaced only when a new pair is actually written, which is a record that opens.
            Pair existing = readPair();
            if (peers.isEmpty()) {
                return new Pair("", new String[0], false, stale.isEmpty() ? "no peer" : "no peer: " + stale.get(0)[1]);
            }
            String[] apps = new String[]{app + " " + edition, peers.get(0)[0] + " " + peers.get(0)[1]};
            // R-12: the record is only re-used when it still names the peer that is there now. Returning the open
            // record unchanged meant a pair naming a peer which had gone was handed back as if it were current.
            if (existing != null && existing.linked && java.util.Arrays.equals(existing.apps, apps)) return existing;
            String id = existing != null && existing.linked ? existing.id : newId();
            String payload = "{\"id\":\"" + id + "\",\"apps\":["
                    + "{\"app\":" + Json.quote(app) + ",\"edition\":" + Json.quote(edition) + ",\"version\":" + Json.quote(version) + "},"
                    + "{\"app\":" + Json.quote(peers.get(0)[0]) + ",\"edition\":" + Json.quote(peers.get(0)[1]) + ",\"version\":\"\"},"
                    + "\"linked_at\":\"" + java.time.OffsetDateTime.now() + "\"}";
            writePayload(pairFile(), "pair", payload);
            return new Pair(id, apps, true, "");
        } catch (Exception e) {
            return new Pair("", new String[0], false, "sync failed: " + e.getClass().getSimpleName());
        }
    }

    /** The pair record as it stands, or null when there is none. */
    public static Pair readPair() {
        Path f = pairFile();
        if (!Files.isRegularFile(f)) return null;
        try {
            Map<String, Object> m = Json.parseObject(Files.readString(f, StandardCharsets.UTF_8).trim());
            byte[] code = code();
            if (code == null) return new Pair("", new String[0], false, "this build carries no code");
            byte[] salt = Base64.getDecoder().decode(Json.str(m, "salt", ""));
            byte[] nonce = Base64.getDecoder().decode(Json.str(m, "nonce", ""));
            byte[] ct = Base64.getDecoder().decode(Json.str(m, "ct", ""));
            String app = Json.str(m, "app", "");
            int v = (int) Json.dbl(m, "v", 0);
            if (v != VERSION && v != LEGACY_VERSION) return new Pair("", new String[0], false, "unknown version " + v);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyIn(m, code, app, salt, v), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD((v + "|" + app + "|" + Json.str(m, "edition", "")).getBytes(StandardCharsets.UTF_8));
            String plain = new String(c.doFinal(ct), StandardCharsets.UTF_8);
            Map<String, Object> body = Json.parseObject(plain);
            String id = Json.str(body, "id", "");
            // R-12: the record carries both apps, so the pair this answers with carries them too. An empty array here
            // made a linked pair look like a pair with nothing in it.
            java.util.List<String> apps = new java.util.ArrayList<>();
            for (Object o : Json.list(body, "apps")) {
                if (!(o instanceof Map<?, ?>)) continue;
                @SuppressWarnings("unchecked")
                Map<String, Object> one = (Map<String, Object>) o;
                apps.add(Json.str(one, "app", "") + " " + Json.str(one, "edition", ""));
            }
            return new Pair(id, apps.toArray(new String[0]), !id.isBlank(), id.isBlank() ? "no pair id" : "");
        } catch (javax.crypto.AEADBadTagException e) {
            return new Pair("", new String[0], false, "the pair record was written with another code");
        } catch (Exception e) {
            return new Pair("", new String[0], false, "pair record unreadable");
        }
    }

    private static String newId() {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x));
        return s.toString();
    }

    private static void writePayload(Path file, String app, String payload) throws Exception {
        byte[] code = code();
        byte[] salt = new byte[16];
        byte[] nonce = new byte[12];
        new SecureRandom().nextBytes(salt);
        new SecureRandom().nextBytes(nonce);
        // R-10, cross-version: the pair record is the one file an older build deletes when it cannot read it. Its
        // sync() reads this file, and a record it cannot open is "not linked", and a record that is not linked is
        // deleted and re-minted with a new id. So this file stays in the envelope and under the construction every
        // version reads (v1, one HKDF pass): an older build that meets this record still finds a linked pair and
        // leaves it alone. The work factor covers the entry files, which are the files that carry the code inside
        // them; this one carries a pair id and two app names, and it is the price of a pairing that survives one app
        // updating alone.
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(code, salt, INFO + app), "AES"),
                new GCMParameterSpec(128, nonce));
        String aad = LEGACY_VERSION + "|" + app + "|" + "pair";
        c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
        byte[] ct = c.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        writeAtomically(file, "{\"v\":" + LEGACY_VERSION + ",\"app\":" + Json.quote(app) + ",\"edition\":\"pair\",\"alg\":\"AES-256-GCM\",\"kdf\":\"HKDF-SHA256\",\"salt\":\""
                + Base64.getEncoder().encodeToString(salt) + "\",\"nonce\":\""
                + Base64.getEncoder().encodeToString(nonce) + "\",\"ct\":\""
                + Base64.getEncoder().encodeToString(ct) + "\"}\n");
    }

    /**
     * Writes a record through a temporary file in the same folder and renames it into place.
     *
     * <p>R-13: the files used to be written straight to their final path, so a reader that arrived mid-write saw a
     * truncated JSON object and reported "pair record unreadable", which reads as "not linked" with no retry. A rename
     * inside one folder is atomic on every filesystem this product runs on, so a reader sees the old record or the new
     * one and never half of either.
     */
    private static void writeAtomically(Path file, String content) throws java.io.IOException {
        Path dir = file.getParent();
        Files.createDirectories(dir);
        preserve(file);
        Path temp = Files.createTempFile(dir, file.getFileName().toString(), ".tmp");
        try {
            Files.writeString(temp, content, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                        java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException noAtomicMove) {
                // a filesystem that cannot rename atomically still gets the write through a complete temporary file
                Files.move(temp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Keeps the file that is about to be replaced, once, as {@code <name>.bak}.
     *
     * <p>R-10: a record this build could not open is never destroyed by a write that follows. If a record is replaced -
     * by a new pair, or by a new entry - the previous bytes are still there to go back to, so a bad migration or a
     * wrong code is recoverable by hand rather than lost.
     */
    private static void preserve(Path file) {
        try {
            if (!Files.isRegularFile(file)) return;
            Path backup = file.resolveSibling(file.getFileName() + ".bak");
            Files.copy(file, backup, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ignored) {
            // a backup that could not be made does not stop the write; the write is atomic either way
        }
    }

    /** Writes this app's file. Returns the path written, or null when this build carries no code. */
    public static Path write(String app, String edition) {
        return writeTo(ownFile(), app, edition);
    }

    /**
     * Writes an entry for the named app at the given path. The app name written here is the name the reader will
     * derive its key from, so an entry is always opened with the writer's identity, never the reader's own.
     */
    public static Path writeTo(Path file, String app, String edition) {
        byte[] code = code();
        if (code == null) return null;
        try {
            byte[] salt = new byte[16];
            byte[] nonce = new byte[12];
            new SecureRandom().nextBytes(salt);
            new SecureRandom().nextBytes(nonce);
            String payload = "{\"code\":\"" + Base64.getEncoder().encodeToString(code)
                    + "\",\"written_at\":\"" + java.time.OffsetDateTime.now() + "\"}";
            String aad = VERSION + "|" + app + "|" + edition;
            int iters = iterations();
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keyFor(code, app, salt, iters), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            byte[] ct = c.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String line = "{\"v\":" + VERSION + ",\"app\":" + Json.quote(app) + ",\"edition\":" + Json.quote(edition)
                    + ",\"alg\":\"AES-256-GCM\",\"kdf\":\"" + KDF + "\",\"iters\":" + iters + ",\"salt\":\""
                    + Base64.getEncoder().encodeToString(salt) + "\",\"nonce\":\""
                    + Base64.getEncoder().encodeToString(nonce) + "\",\"ct\":\""
                    + Base64.getEncoder().encodeToString(ct) + "\"}";
            writeAtomically(file, line + "\n");
            return file;
        } catch (Exception e) {
            return null;
        }
    }

    /** Reads a peer's file with this build's code. Never throws: anything unreadable is simply not a peer. */
    public static Peer read(Path file) {
        byte[] code = code();
        if (code == null) return new Peer("", "", false, "this build carries no code");
        if (file == null || !Files.isRegularFile(file)) return new Peer("", "", false, "no file");
        try {
            Map<String, Object> m = Json.parseObject(Files.readString(file, StandardCharsets.UTF_8).trim());
            int v = (int) Json.dbl(m, "v", 0);
            String app = Json.str(m, "app", "");
            String edition = Json.str(m, "edition", "");
            // R-10: a file written before the work factor is still opened, with the construction it was written with,
            // so upgrading this build never locks an install out of the peers it was already linked to.
            if (v != VERSION && v != LEGACY_VERSION) {
                return new Peer(app, edition, false, "written by a newer build (format " + v
                        + "), so this build leaves it alone");
            }
            if (app.isBlank()) return new Peer(app, edition, false, "no app name");
            byte[] salt = Base64.getDecoder().decode(Json.str(m, "salt", ""));
            byte[] nonce = Base64.getDecoder().decode(Json.str(m, "nonce", ""));
            byte[] ct = Base64.getDecoder().decode(Json.str(m, "ct", ""));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keyIn(m, code, app, salt, v), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD((v + "|" + app + "|" + edition).getBytes(StandardCharsets.UTF_8));
            byte[] plain = c.doFinal(ct);
            String text = new String(plain, StandardCharsets.UTF_8);
            if (!text.contains("\"code\"")) return new Peer(app, edition, false, "no code inside");
            return new Peer(app, edition, true, "");
        } catch (javax.crypto.AEADBadTagException e) {
            return new Peer("", "", false, "the codes do not match");
        } catch (Exception e) {
            return new Peer("", "", false, "unreadable: " + e.getClass().getSimpleName());
        }
    }

    /**
     * The stretch count for new files. A test build may lower it with -Ddsx.ecosystemKdfIters so a suite that writes
     * many files stays quick. A shipped build never reads the property at all, so nothing outside can lower the
     * stretch of a package that is already installed.
     */
    public static int iterations() {
        String p = com.dsx.core.BuildFlags.testProperty("dsx.ecosystemKdfIters", "");
        if (!p.isBlank()) {
            try {
                int v = Integer.parseInt(p.trim());
                if (v >= 1_000) return v;
            } catch (NumberFormatException ignored) {
                // fall through to the shipped count
            }
        }
        return ITERATIONS;
    }

    /**
     * What is wrong with the code this build carries, in the words the page shows. Empty when there is nothing to say.
     *
     * <p>R-10: the format can only be as strong as the code. A code shorter than {@link #MIN_CODE_BYTES} is reported
     * rather than refused, because refusing it would stop an install that already carries one from linking at all.
     */
    public static String codeProblem() {
        byte[] c = code();
        if (c == null) return "";
        if (c.length < MIN_CODE_BYTES) {
            return "the linking code is " + c.length + " bytes; " + MIN_CODE_BYTES
                    + " are needed for the work factor to protect it, so this install should be issued a longer one";
        }
        return "";
    }

    /** The key a file was written with, from the file's own version: stretched now, one HKDF pass before. */
    private static byte[] keyIn(Map<String, Object> m, byte[] code, String app, byte[] salt, int version)
            throws Exception {
        if (version == LEGACY_VERSION) return hkdf(code, salt, INFO + app);
        int iters = (int) Json.dbl(m, "iters", ITERATIONS);
        if (iters < 1_000) iters = ITERATIONS;
        return keyFor(code, app, salt, iters);
    }

    /** The key for one file: the code stretched with that file's own salt and the app's info, once per salt. */
    static byte[] keyFor(byte[] code, String app, byte[] salt, int iters) throws Exception {
        // the code is part of the key: a cached entry for one code must never answer for another, or a wrong code
        // would open a file this process had already opened with the right one
        String cacheKey = app + "|" + iters + "|" + Base64.getEncoder().encodeToString(salt) + "|"
                + Base64.getEncoder().encodeToString(
                        java.security.MessageDigest.getInstance("SHA-256").digest(code));
        byte[] hit = KEYS.get(cacheKey);
        if (hit != null) return hit;
        byte[] key = derive(code, salt, iters, INFO + app);
        KEYS.put(cacheKey, key);
        return key;
    }

    /**
     * PBKDF2-HMAC-SHA256 over the code bytes, with the app's info folded into the salt so one file's key is not
     * another's.
     *
     * <p>The password is the code bytes, exactly: no character set sits between them. The JCE's PBEKeySpec takes a
     * char[], and its PBKDF2 encodes those chars as UTF-8, so a code byte at or above 0x80 would arrive as two bytes
     * and every peer would have to reproduce that round trip to derive the same key. Doing the HMAC loop here over the
     * bytes leaves nothing to reproduce: password = the code bytes, salt = the file's 16-byte salt followed by the
     * ASCII bytes of {@code info}, iterations as carried in the file, output 32 bytes (one block, so no block counter
     * beyond 1). Verified against the JCE in LinkWorkFactorTest for a code whose bytes are all ASCII, where the two
     * routes must agree.
     */
    static byte[] derive(byte[] code, byte[] salt, int iters, String info) throws Exception {
        byte[] infoBytes = info.getBytes(StandardCharsets.UTF_8);
        byte[] salted = new byte[salt.length + infoBytes.length + 4];
        System.arraycopy(salt, 0, salted, 0, salt.length);
        System.arraycopy(infoBytes, 0, salted, salt.length, infoBytes.length);
        salted[salted.length - 1] = 1;                       // the block index, one block of 32 bytes
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(code, "HmacSHA256"));
        byte[] u = mac.doFinal(salted);
        byte[] out = u.clone();
        for (int i = 1; i < iters; i++) {
            u = mac.doFinal(u);
            for (int b = 0; b < out.length; b++) out[b] ^= u[b];
        }
        return out;
    }

    static byte[] hkdf(byte[] ikm, byte[] salt, String info) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(salt.length == 0 ? new byte[32] : salt, "HmacSHA256"));
        byte[] prk = mac.doFinal(ikm);
        mac.init(new SecretKeySpec(prk, "HmacSHA256"));
        mac.update(info.getBytes(StandardCharsets.UTF_8));
        mac.update((byte) 1);
        byte[] out = mac.doFinal();
        byte[] key = new byte[32];
        System.arraycopy(out, 0, key, 0, 32);
        return key;
    }
}
