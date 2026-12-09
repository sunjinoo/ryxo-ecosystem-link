package com.dsx.core;

import com.dsx.theme.Theme;
import com.dsx.theme.Themes;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.nio.file.attribute.PosixFilePermission;

/**
 * The store the Theme Studio saves into.
 *
 * <p>A saved theme is not a readable file: the payload is encrypted with AES-GCM under a per-install key, and the file
 * name is the SHA-256 of the theme's id, so neither the contents nor the name gives away what the user made. Only the
 * application can read an entry back.
 *
 * <p>What this does and does not do, stated so nobody has to guess: it stops a theme being copied out, edited in a text
 * editor, or recognised from its file name. It does not protect against someone who can already read the user's profile
 * on the same machine, because the key file sits beside the store. The key file is created owner-read-write where the
 * filesystem supports it.
 *
 * <p>Export is the deliberate exception: an exported theme is plain JSON, because the point of exporting is to hand it to
 * someone else. Exporting is a separate, explicit action.
 */
public final class ThemeVault {

    private static final byte[] MAGIC = "RYXOTHEME1".getBytes(StandardCharsets.US_ASCII);
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private ThemeVault() { }

    public static Path store() {
        Path p = AppPaths.root().resolve("theme-store");
        try {
            Files.createDirectories(p);
        } catch (Exception ignored) {
        }
        return p;
    }

    public static Path keyFile() {
        return AppPaths.root().resolve("theme-store.key");
    }

    /** The per-install key, created on first use. */
    public static SecretKey key() throws IOException {
        Path k = keyFile();
        if (!Files.isRegularFile(k)) {
            try {
                KeyGenerator kg = KeyGenerator.getInstance("AES");
                kg.init(256);
                SecretKey fresh = kg.generateKey();
                Files.createDirectories(k.getParent());
                Files.write(k, fresh.getEncoded());
                try {
                    Set<PosixFilePermission> perms = EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE);
                    Files.setPosixFilePermissions(k, perms);
                } catch (UnsupportedOperationException ignored) {
                    // Windows: the file inherits the profile's own permissions
                }
            } catch (Exception e) {
                throw new IOException("the theme key could not be created: " + e.getMessage(), e);
            }
        }
        return new SecretKeySpec(Files.readAllBytes(k), "AES");
    }

    /** The opaque file name for a theme id: the SHA-256 of the id, so the name says nothing about the theme. */
    public static String fileNameFor(String id) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(("ryxo-theme:" + id).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 16; i++) sb.append(String.format("%02x", h[i]));
            return sb + ".t";
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    /** Saves a theme into the store and returns the file it wrote. */
    public static Path save(Theme t) throws IOException {
        if (t == null || t.id == null || t.id.isBlank()) throw new IOException("a theme needs an id before it can be saved");
        String json = Themes.exportJson(t);
        Path target = store().resolve(fileNameFor(t.id));
        byte[] iv = new byte[IV_BYTES];
        new SecureRandom().nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] body = cipher.doFinal(json.getBytes(StandardCharsets.UTF_8));
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            out.write(MAGIC);
            out.write(iv);
            out.write(body);
            Path tmp = store().resolve(target.getFileName() + ".tmp");
            Files.write(tmp, out.toByteArray());
            Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return target;
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("the theme could not be saved: " + e.getMessage(), e);
        }
    }

    /** Reads one stored theme by id, or null when there is none. */
    public static Theme load(String id) {
        Path p = store().resolve(fileNameFor(id));
        if (!Files.isRegularFile(p)) return null;
        try {
            return Themes.fromJson(decrypt(p));
        } catch (Exception e) {
            Log.warn("theme store: " + p.getFileName() + " could not be read: " + Log.describe(e));
            return null;
        }
    }

    /** Every theme in the store. A file that will not decrypt is skipped and logged, never invented. */
    public static List<Theme> all() {
        List<Theme> out = new ArrayList<>();
        Path dir = store();
        try (var s = Files.list(dir)) {
            for (Path p : s.sorted().toList()) {
                if (!p.getFileName().toString().endsWith(".t")) continue;
                try {
                    Theme t = Themes.fromJson(decrypt(p));
                    if (t != null && t.id != null) out.add(t);
                } catch (Exception e) {
                    Log.warn("theme store: skipping " + p.getFileName() + ": " + Log.describe(e));
                }
            }
        } catch (Exception e) {
            Log.warn("theme store: could not list " + dir + ": " + Log.describe(e));
        }
        return out;
    }

    public static boolean exists(String id) {
        return Files.isRegularFile(store().resolve(fileNameFor(id)));
    }

    public static boolean delete(String id) throws IOException {
        return Files.deleteIfExists(store().resolve(fileNameFor(id)));
    }

    /** The explicit plain-JSON export: handing a theme to someone else. Not used by save. */
    public static void export(Theme t, Path target) throws IOException {
        Files.write(target, Themes.exportJson(t).getBytes(StandardCharsets.UTF_8));
    }

    private static String decrypt(Path p) throws Exception {
        byte[] all = Files.readAllBytes(p);
        if (all.length < MAGIC.length + IV_BYTES + 1) throw new IOException("the stored theme is too short");
        for (int i = 0; i < MAGIC.length; i++) {
            if (all[i] != MAGIC[i]) throw new IOException("the file is not a RYXO theme");
        }
        byte[] iv = new byte[IV_BYTES];
        System.arraycopy(all, MAGIC.length, iv, 0, IV_BYTES);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
        byte[] body = new byte[all.length - MAGIC.length - IV_BYTES];
        System.arraycopy(all, MAGIC.length + IV_BYTES, body, 0, body.length);
        return new String(cipher.doFinal(body), StandardCharsets.UTF_8);
    }
}
