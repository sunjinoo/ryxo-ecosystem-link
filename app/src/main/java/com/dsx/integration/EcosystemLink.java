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
import java.util.Map;
import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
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
    public static final int VERSION = 1;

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
        String base = System.getenv("XDG_DATA_HOME");
        Path root = (base == null || base.isBlank())
                ? Paths.get(System.getProperty("user.home"), ".local", "share")
                : Paths.get(base);
        return root.resolve(app).resolve("link").resolve(FILE_NAME);
    }

    /** The code this build carries: a property, a provisioned file, or the packaged resource. Null when it has none. */
    public static byte[] code() {
        String prop = System.getProperty("dsx.ecosystemCode", "");
        if (!prop.isBlank()) return Base64.getDecoder().decode(prop.trim());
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
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(hkdf(code, salt, INFO + app), "AES"),
                    new GCMParameterSpec(128, nonce));
            c.updateAAD(aad.getBytes(StandardCharsets.UTF_8));
            byte[] ct = c.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String line = "{\"v\":" + VERSION + ",\"app\":" + Json.quote(app) + ",\"edition\":" + Json.quote(edition)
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
        if (code == null) return new Peer("", "", false, "this build carries no code");
        if (file == null || !Files.isRegularFile(file)) return new Peer("", "", false, "no file");
        try {
            Map<String, Object> m = Json.parseObject(Files.readString(file, StandardCharsets.UTF_8).trim());
            int v = (int) Json.dbl(m, "v", 0);
            String app = Json.str(m, "app", "");
            String edition = Json.str(m, "edition", "");
            if (v != VERSION) return new Peer(app, edition, false, "unknown version " + v);
            if (app.isBlank()) return new Peer(app, edition, false, "no app name");
            byte[] salt = Base64.getDecoder().decode(Json.str(m, "salt", ""));
            byte[] nonce = Base64.getDecoder().decode(Json.str(m, "nonce", ""));
            byte[] ct = Base64.getDecoder().decode(Json.str(m, "ct", ""));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(hkdf(code, salt, INFO + app), "AES"),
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
