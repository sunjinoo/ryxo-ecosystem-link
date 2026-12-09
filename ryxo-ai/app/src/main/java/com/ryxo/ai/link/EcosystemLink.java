package com.ryxo.ai.link;

import com.ryxo.ai.core.AppPaths;
import com.ryxo.ai.core.Json;
import com.ryxo.ai.core.Log;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The ecosystem linking code, AI side: how the RYXO apps recognise each other as one family.
 *
 * <p>Membership, not authority. A linked peer never raises a pair's state, never grants Full and never grants machine
 * control; the signed record and its pinned fingerprint remain the only thing that does. What this class answers is
 * "is that app one of ours", by reading a file the peer wrote and opening it with the same code this build carries.
 *
 * <p>An app without the code sees nothing: it cannot open the file, cannot learn the code from it, and cannot forge
 * one, because the key is derived from the code itself.
 *
 * <p>This is the reference implementation from the contract (section 14) and the reference page, carried over with the
 * same file path shape, the same KDF info string, the same associated data and the same envelope. Do not invent a
 * variant: two apps that each invent their own envelope link with nothing.
 */
public final class EcosystemLink {

    /** Test hook: when set, it stands in for the code this build carries. Empty means no code at all. */
    public static String codeOverride = null;

    /** One file per app in the shared folder the contract names, so both apps write into the same place. */
    public static final String SHARED_FOLDER = "ryxo-ecosystem";
    public static final String FILE_SUFFIX = ".link";
    public static final String INFO = "ryxo-link-v1:";
    public static final int VERSION = 1;

    /** The app names the contract knows. The AI writes {@code ai} and reads the others. */
    public static final String SELF = "ai";
    public static final String[] KNOWN_APPS = {"desktop", "ai", "player"};

    /** Set by tests to keep every file out of the real home directories. */
    public static String dataHomeOverride;
    public static String configHomeOverride;

    private EcosystemLink() {
    }

    /** The states a peer can be in. Each one is a different sentence to a person, not one generic refusal. */
    public static final String LINKED = "linked";
    public static final String NO_FILE = "no-file";
    public static final String OTHER_CODE = "other-code";
    public static final String OLD_VERSION = "old-version";
    public static final String UNREADABLE = "unreadable";
    public static final String NO_CODE_HERE = "no-code-here";

    /** What a peer's file turned out to be. */
    public static final class Peer {
        public final String app;
        public final String edition;
        public final boolean linked;
        public final String problem;
        /** One of the state codes above: a peer that is not linked is not the same as a peer with a different code. */
        public final String state;

        Peer(String app, String edition, boolean linked, String problem) {
            this(app, edition, linked, problem, linked ? LINKED : UNREADABLE);
        }

        Peer(String app, String edition, boolean linked, String problem, String state) {
            this.app = app;
            this.edition = edition;
            this.linked = linked;
            this.problem = problem;
            this.state = state;
        }
    }

    /**
     * The shared folder both apps write into: $XDG_DATA_HOME/ryxo-ecosystem, or ~/.local/share/ryxo-ecosystem when
     * XDG_DATA_HOME is unset. The copy in an app's own data folder is not part of the link test and does not count.
     */
    public static Path sharedRoot() {
        String data = dataHomeOverride != null ? dataHomeOverride : System.getenv("XDG_DATA_HOME");
        Path dataRoot = (data == null || data.isBlank())
                ? Paths.get(System.getProperty("user.home"), ".local", "share")
                : Paths.get(data);
        return dataRoot.resolve(SHARED_FOLDER);
    }

    /** This app's own entry: {@code <shared>/link/ai.link}, and nothing else. */
    public static Path ownFile() {
        return sharedRoot().resolve("link").resolve(SELF + FILE_SUFFIX);
    }

    /** Another app's entry in the same shared folder. Never written here, only read. */
    public static Path peerFile(String app) {
        return sharedRoot().resolve("link").resolve(app + FILE_SUFFIX);
    }

    /**
     * The code this build carries: a property for tests, a provisioned file the installer writes, or the packaged
     * resource. Null when it has none, which is the default for Lite and for any Max build without the capability.
     */
    public static byte[] code() {
        // For the self-tests only: "" means a build that carries no code, which the shipped build never is.
        String forced = codeOverride;
        if (forced != null) {
            if (forced.isBlank()) return null;
            try {
                return Base64.getDecoder().decode(forced.trim());
            } catch (Exception ignored) {
                return null;
            }
        }
        String prop = System.getProperty("ryxo.ecosystemCode", "");
        if (!prop.isBlank()) {
            try {
                return Base64.getDecoder().decode(prop.trim());
            } catch (Exception ignored) {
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
            if (in != null) {
                return Base64.getDecoder().decode(new String(in.readAllBytes(), StandardCharsets.UTF_8).trim());
            }
        } catch (Exception ignored) {
            // no code
        }
        return null;
    }

    /** Writes this app's file. Returns the path written, or null when this build carries no code. */
    public static Path write(String app, String edition) {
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
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(code, salt, INFO + app), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            byte[] ct = c.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String line = "{\"v\":" + VERSION + ",\"app\":" + quote(app) + ",\"edition\":" + quote(edition)
                    + ",\"alg\":\"AES-256-GCM\",\"kdf\":\"HKDF-SHA256\",\"salt\":\""
                    + Base64.getEncoder().encodeToString(salt) + "\",\"nonce\":\""
                    + Base64.getEncoder().encodeToString(nonce) + "\",\"ct\":\""
                    + Base64.getEncoder().encodeToString(ct) + "\"}";
            Path file = ownFile();
            Files.createDirectories(file.getParent());
            Files.writeString(file, line + "\n", StandardCharsets.UTF_8);
            return file;
        } catch (Exception e) {
            return null;
        }
    }

    /** Writes an entry at an explicit path, so a test can stand in for another app without touching the real home. */
    public static Path writeForTest(Path file, String app, String edition) {
        byte[] code = code();
        if (code == null) return null;
        try {
            byte[] salt = new byte[16];
            byte[] nonce = new byte[12];
            new SecureRandom().nextBytes(salt);
            new SecureRandom().nextBytes(nonce);
            String payload = "{\"code\":\"" + Base64.getEncoder().encodeToString(code)
                    + "\",\"written_at\":\"" + java.time.OffsetDateTime.now() + "\"}";
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(code, salt, INFO + app), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD((VERSION + "|" + app + "|" + edition).getBytes(StandardCharsets.UTF_8));
            byte[] ct = c.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String line = "{\"v\":" + VERSION + ",\"app\":" + quote(app) + ",\"edition\":" + quote(edition)
                    + ",\"alg\":\"AES-256-GCM\",\"kdf\":\"HKDF-SHA256\",\"salt\":\""
                    + Base64.getEncoder().encodeToString(salt) + "\",\"nonce\":\""
                    + Base64.getEncoder().encodeToString(nonce) + "\",\"ct\":\""
                    + Base64.getEncoder().encodeToString(ct) + "\"}";
            Files.createDirectories(file.getParent());
            Files.writeString(file, line + "\n", StandardCharsets.UTF_8);
            return file;
        } catch (Exception e) {
            return null;
        }
    }

    /** Reads a peer's file with this build's code. Never throws: anything unreadable is simply not a peer. */
    public static Peer read(Path file) {
        byte[] code = code();
        if (code == null) return new Peer("", "", false, "this build carries no code", NO_CODE_HERE);
        if (file == null || !Files.isRegularFile(file)) return new Peer("", "", false, "no file", NO_FILE);
        try {
            Map<String, Object> m = Json.parseObject(Files.readString(file, StandardCharsets.UTF_8).trim());
            int v = (int) Json.dbl(m.get("v"), 0);
            String app = Json.str(m.get("app"), "");
            String edition = Json.str(m.get("edition"), "");
            if (v != VERSION) return new Peer(app, edition, false, "unknown version " + v, OLD_VERSION);
            if (app.isBlank()) return new Peer(app, edition, false, "no app name", UNREADABLE);
            byte[] salt = Base64.getDecoder().decode(Json.str(m.get("salt"), ""));
            byte[] nonce = Base64.getDecoder().decode(Json.str(m.get("nonce"), ""));
            byte[] ct = Base64.getDecoder().decode(Json.str(m.get("ct"), ""));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(hkdf(code, salt, INFO + app), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD((v + "|" + app + "|" + edition).getBytes(StandardCharsets.UTF_8));
            byte[] plain = c.doFinal(ct);
            String text = new String(plain, StandardCharsets.UTF_8);
            if (!text.contains("\"code\"")) return new Peer(app, edition, false, "no code inside", UNREADABLE);
            return new Peer(app, edition, true, "");
        } catch (javax.crypto.AEADBadTagException e) {
            // A different code. One log line, the file is left alone, and the person is shown nothing.
            Log.info("link", "a peer file did not open under this build's code");
            return new Peer("", "", false, "the codes do not match", OTHER_CODE);
        } catch (Exception e) {
            return new Peer("", "", false, "unreadable: " + e.getClass().getSimpleName(), UNREADABLE);
        }
    }

    /**
     * Every known app except this one, linked or not, each with the state it is in.
     *
     * <p>A peer that has written no file is reported as such, and that sentence says what it can and cannot mean: a
     * Desktop built without the linking code writes none, so an absent file is not the same as a wrong edition, and
     * neither is the same as a file that will not open under this build's code.
     */
    public static List<Peer> states() {
        List<Peer> out = new ArrayList<Peer>();
        for (String app : KNOWN_APPS) {
            if (SELF.equals(app)) continue;
            Peer p = read(peerFile(app));
            out.add(new Peer(p.app.isEmpty() ? app : p.app, p.edition, p.linked, p.problem, p.state));
        }
        return out;
    }

    /** Every known app except this one, read at the moment the person or the start-up asks. */
    public static List<Peer> peers() {
        List<Peer> out = new ArrayList<Peer>();
        for (String app : KNOWN_APPS) {
            if (SELF.equals(app)) continue;
            Peer p = read(peerFile(app));
            if (p.linked) out.add(p);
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

    private static String quote(String s) {
        return "\"" + (s == null ? "" : s.replace("\\", "\\\\").replace("\"", "\\\"")) + "\"";
    }

    /** The pair record both apps share: written by whichever syncs first, and never rewritten while it opens. */
    public static final String PAIR_APP = "pair";

    public static Path pairFile() { return sharedRoot().resolve("pair.json"); }

    /** What a pair record says, and whether this build could open it. */
    public static final class Pair {
        public final String id;
        public final String linkedAt;
        public final java.util.List<String> apps;
        public final boolean valid;
        public final String problem;

        Pair(boolean valid, String problem, String id, String linkedAt, java.util.List<String> apps) {
            this.valid = valid;
            this.problem = problem;
            this.id = id == null ? "" : id;
            this.linkedAt = linkedAt == null ? "" : linkedAt;
            this.apps = apps == null ? java.util.List.of() : apps;
        }
    }

    /** Reads the shared pair record. Never throws: anything unreadable is simply not a pair record. */
    public static Pair readPair() {
        byte[] code = code();
        if (code == null) return new Pair(false, "this build carries no code", null, null, null);
        Path f = pairFile();
        if (!Files.isRegularFile(f)) return new Pair(false, "no pair record", null, null, null);
        try {
            Map<String, Object> m = Json.parseObject(Files.readString(f, StandardCharsets.UTF_8).trim());
            int v = Json.i(m.get("v"), 0);
            String app = Json.str(m.get("app"), "");
            String edition = Json.str(m.get("edition"), "");
            if (v != VERSION || !PAIR_APP.equals(app)) return new Pair(false, "not a pair record", null, null, null);
            byte[] salt = Base64.getDecoder().decode(Json.str(m.get("salt"), ""));
            byte[] nonce = Base64.getDecoder().decode(Json.str(m.get("nonce"), ""));
            byte[] ct = Base64.getDecoder().decode(Json.str(m.get("ct"), ""));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(hkdf(code, salt, INFO + app), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD((v + "|" + app + "|" + edition).getBytes(StandardCharsets.UTF_8));
            Map<String, Object> p = Json.parseObject(new String(c.doFinal(ct), StandardCharsets.UTF_8));
            java.util.List<String> apps = new ArrayList<String>();
            for (Object o : Json.arr(p.get("apps"))) {
                Map<String, Object> a = Json.obj(o);
                apps.add(Json.str(a.get("app"), "") + ":" + Json.str(a.get("edition"), ""));
            }
            String id = Json.str(p.get("id"), "");
            if (id.length() != 32) return new Pair(false, "no id inside", null, null, null);
            return new Pair(true, "", id, Json.str(p.get("linked_at"), ""), apps);
        } catch (javax.crypto.AEADBadTagException e) {
            return new Pair(false, "the codes do not match", null, null, null);
        } catch (Exception e) {
            return new Pair(false, "unreadable: " + e.getClass().getSimpleName(), null, null, null);
        }
    }

    /**
     * The pair record, kept as it is when it already opens: the id belongs to the pair, not to a sync, so it stays the
     * same for as long as the two apps are paired. A fresh one is written only when there is nothing to keep.
     */
    public static Pair ensurePair(java.util.List<String[]> apps) {
        Pair existing = readPair();
        if (existing.valid) return existing;
        byte[] code = code();
        if (code == null) return existing;
        try {
            byte[] salt = new byte[16];
            byte[] nonce = new byte[12];
            new SecureRandom().nextBytes(salt);
            new SecureRandom().nextBytes(nonce);
            byte[] idBytes = new byte[16];
            new SecureRandom().nextBytes(idBytes);
            StringBuilder hex = new StringBuilder();
            for (byte b : idBytes) hex.append(String.format("%02x", b));
            java.util.List<Object> list = new ArrayList<Object>();
            for (String[] a : apps) list.add(Json.map("app", a[0], "edition", a[1]));
            Map<String, Object> payload = Json.map("id", hex.toString(), "apps", list,
                    "linked_at", java.time.OffsetDateTime.now().toString());
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(code, salt, INFO + PAIR_APP), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD((VERSION + "|" + PAIR_APP + "|" + PAIR_APP).getBytes(StandardCharsets.UTF_8));
            byte[] ct = c.doFinal(Json.write(payload).getBytes(StandardCharsets.UTF_8));
            String line = "{\"v\":" + VERSION + ",\"app\":" + quote(PAIR_APP) + ",\"edition\":" + quote(PAIR_APP)
                    + ",\"alg\":\"AES-256-GCM\",\"kdf\":\"HKDF-SHA256\",\"salt\":\""
                    + Base64.getEncoder().encodeToString(salt) + "\",\"nonce\":\""
                    + Base64.getEncoder().encodeToString(nonce) + "\",\"ct\":\""
                    + Base64.getEncoder().encodeToString(ct) + "\"}";
            Path file = pairFile();
            Files.createDirectories(file.getParent());
            Files.writeString(file, line + "\n", StandardCharsets.UTF_8);
            return readPair();
        } catch (Exception e) {
            return new Pair(false, "could not write: " + e.getClass().getSimpleName(), null, null, null);
        }
    }

    /** Drops the shared pair record: two apps that are no longer linked must not leave a record saying they are. */
    public static boolean deletePair() {
        try {
            return Files.deleteIfExists(pairFile());
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * One sync of the shared folder: this app's own entry, then the pair record. A record is written only when a peer
     * opens; when none does it is removed, and the answer is that nothing is linked.
     */
    public static Pair syncPair(String ownEdition) {
        write(SELF, ownEdition);
        Peer peer = read(peerFile("desktop"));
        if (!peer.linked) {
            deletePair();
            return new Pair(false, "no peer", null, null, null);
        }
        return ensurePair(java.util.List.of(new String[]{SELF, ownEdition},
                new String[]{peer.app, peer.edition}));
    }
}
