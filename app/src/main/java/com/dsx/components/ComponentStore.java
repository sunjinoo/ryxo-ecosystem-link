package com.dsx.components;

import com.dsx.core.AppPaths;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Where installed components live.
 *
 * <p>Files are laid down encrypted, beside the application, in the component's own folder - so a component's payload
 * is not a loose file anyone can lift out of the install directory. This is encryption at rest with a key kept on the
 * same machine: it stops casual copying and casual reading, and it is not a claim that a determined owner of the
 * machine cannot get at the files. Nothing here is presented as stronger than that.
 */
public final class ComponentStore {

    private static final byte[] MAGIC = "RYXOC1".getBytes(StandardCharsets.US_ASCII);
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    public static final class State {
        public final boolean installed;
        public final String detail;

        State(boolean installed, String detail) {
            this.installed = installed;
            this.detail = detail;
        }
    }

    public Path root() {
        return AppPaths.root().resolve("components");
    }

    public Path folder(Component c) {
        return root().resolve(c.id);
    }

    public Path keyFile() {
        return AppPaths.root().resolve("component.key");
    }

    /** The per-install key, created on first use with owner-only permissions where the filesystem supports it. */
    public SecretKey key() throws IOException {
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
                throw new IOException("the component key could not be created: " + e.getMessage(), e);
            }
        }
        return new SecretKeySpec(Files.readAllBytes(k), "AES");
    }

    /** Installed, missing, or installed but failing its recorded checksum. */
    public State state(Component c) {
        Path dir = folder(c);
        Path enc = dir.resolve(c.id + ".enc");
        Path meta = dir.resolve("installed.txt");
        if (!Files.isRegularFile(enc) || !Files.isRegularFile(meta)) {
            return new State(false, "not installed");
        }
        try {
            String recorded = Files.readString(meta, StandardCharsets.UTF_8).trim();
            Path plain = open(c);
            try {
                String actual = sha256(plain);
                if (!recorded.isEmpty() && !recorded.equalsIgnoreCase(actual)) {
                    return new State(false, "installed but does not match the checksum recorded at install time");
                }
            } finally {
                Files.deleteIfExists(plain);
            }
            return new State(true, "installed, " + Files.size(enc) + " bytes on disk, encrypted at rest");
        } catch (Exception e) {
            return new State(false, "installed but cannot be read: " + e.getMessage());
        }
    }

    /** Every component folder on disk, whether or not this build's catalogue still lists it. */
    public List<String> installedIds() {
        List<String> out = new ArrayList<>();
        Path r = root();
        if (!Files.isDirectory(r)) return out;
        try (var s = Files.list(r)) {
            for (Path p : s.toList()) {
                String id = p.getFileName().toString();
                if (Files.isRegularFile(p.resolve(id + ".enc"))) out.add(id);
            }
        } catch (IOException ignored) {
        }
        return out;
    }

    /**
     * Takes a downloaded or bundled payload, checks it against the catalogue's checksum, and lays it down encrypted.
     * A payload that does not match is refused and nothing is written.
     */
    public void install(Component c, Path payload) throws IOException {
        if (!Files.isRegularFile(payload)) throw new IOException("there is no file at " + payload);
        if (!c.sha256.isEmpty()) {
            String actual = sha256(payload);
            if (!c.sha256.equalsIgnoreCase(actual)) {
                throw new IOException(c.name + " does not match its published checksum, so nothing was installed");
            }
        }
        Path dir = folder(c);
        Files.createDirectories(dir);
        Path enc = dir.resolve(c.id + ".enc");
        Path tmp = dir.resolve(c.id + ".enc.part");
        try {
            encrypt(payload, tmp);
            Files.move(tmp, enc, StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(dir.resolve("installed.txt"), sha256(payload), StandardCharsets.UTF_8);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** Decrypts the component to a temporary file for the app to use. The caller deletes it. */
    public Path open(Component c) throws IOException {
        Path enc = folder(c).resolve(c.id + ".enc");
        if (!Files.isRegularFile(enc)) throw new IOException(c.name + " is not installed");
        Path out = Files.createTempFile("ryxo-" + c.id + "-", ".payload");
        try (InputStream in = Files.newInputStream(enc); OutputStream os = Files.newOutputStream(out)) {
            byte[] header = in.readNBytes(MAGIC.length);
            if (header.length != MAGIC.length) throw new IOException("the stored file is too short to be a component");
            for (int i = 0; i < MAGIC.length; i++) if (header[i] != MAGIC[i]) throw new IOException("the stored file is not a RYXO component");
            byte[] iv = in.readNBytes(IV_BYTES);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            byte[] body = in.readAllBytes();
            byte[] plain;
            try {
                plain = cipher.doFinal(body);
            } catch (Exception e) {
                throw new IOException("the stored file could not be decrypted: " + e.getMessage());
            }
            os.write(plain);
        } catch (IOException e) {
            Files.deleteIfExists(out);
            throw e;
        } catch (Exception e) {
            Files.deleteIfExists(out);
            throw new IOException("the stored file could not be decrypted: " + e.getMessage());
        }
        return out;
    }

    public void remove(Component c) throws IOException {
        Path dir = folder(c);
        if (!Files.exists(dir)) return;
        try (var s = Files.walk(dir)) {
            List<Path> all = s.sorted(java.util.Comparator.reverseOrder()).toList();
            for (Path p : all) Files.deleteIfExists(p);
        }
    }

    private void encrypt(Path plain, Path target) throws IOException {
        try {
            byte[] iv = new byte[IV_BYTES];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            try (OutputStream out = Files.newOutputStream(target)) {
                out.write(MAGIC);
                out.write(iv);
                try (InputStream in = Files.newInputStream(plain)) {
                    byte[] buf = new byte[1 << 20];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        byte[] piece = cipher.update(buf, 0, n);
                        if (piece != null) out.write(piece);
                    }
                }
                byte[] last = cipher.doFinal();
                if (last != null) out.write(last);
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("the component could not be encrypted: " + e.getMessage(), e);
        }
    }

    public static String sha256(Path file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buf = new byte[1 << 20];
                int n;
                while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            }
            StringBuilder b = new StringBuilder();
            for (byte x : md.digest()) b.append(String.format("%02x", x));
            return b.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("SHA-256 is not available in this Java runtime", e);
        }
    }
}
