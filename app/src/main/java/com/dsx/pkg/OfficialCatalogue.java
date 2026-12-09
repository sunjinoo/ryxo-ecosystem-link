package com.dsx.pkg;

import com.dsx.core.Json;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.PublicKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The official package catalogue, with its signature checked before anything in it is offered as official.
 *
 * <p>An entry is only ever "official" when the signature over the entries verifies with the publisher's public
 * key. A catalogue that is unsigned, edited after signing, or signed with another key is reported exactly as
 * that, and its packages are treated as third party.
 */
public final class OfficialCatalogue {

    public enum Status { VERIFIED, UNSIGNED, TAMPERED, NO_KEY, MISSING }

    public static final class Entry {
        public final String id;
        public final String kind;
        public final String name;
        public final String version;
        public final String sha256;
        public final long sizeBytes;
        public final String url;

        Entry(Map<String, Object> m) {
            id = Json.str(m, "id", "");
            kind = Json.str(m, "kind", "plugin");
            name = Json.str(m, "name", id);
            version = Json.str(m, "version", "");
            sha256 = Json.str(m, "sha256", "");
            sizeBytes = (long) Json.dbl(m, "sizeBytes", 0);
            url = Json.str(m, "url", "");
        }

        @Override public String toString() { return name + " " + version + " (" + kind + ")"; }
    }

    public final Status status;
    public final String detail;
    public final List<Entry> entries;

    private OfficialCatalogue(Status status, String detail, List<Entry> entries) {
        this.status = status;
        this.detail = detail;
        this.entries = entries;
    }

    public boolean official() {
        return status == Status.VERIFIED;
    }

    /** Loads the catalogue and verifies it against the publisher's public key. */
    public static OfficialCatalogue load(Path file, PublicKey key) {
        if (file == null || !Files.isRegularFile(file)) {
            return new OfficialCatalogue(Status.MISSING, "no catalogue file at " + file, new ArrayList<>());
        }
        try {
            Map<String, Object> root = Json.parseObject(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
            List<Object> raw = Json.list(root, "entries");
            List<Entry> entries = new ArrayList<>();
            if (raw != null) {
                for (Object o : raw) {
                    if (o instanceof Map) {
                        @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
                        entries.add(new Entry(m));
                    }
                }
            }
            String signature = Json.str(root, "signature", "");
            if (key == null) return new OfficialCatalogue(Status.NO_KEY, "no public key to check the catalogue against", entries);
            if (signature.isEmpty()) return new OfficialCatalogue(Status.UNSIGNED, "the catalogue carries no signature", entries);
            String canonical = canonical(raw == null ? new ArrayList<>() : raw);
            boolean ok = PackageSignature.verify(canonical, signature, key);
            return ok
                    ? new OfficialCatalogue(Status.VERIFIED, entries.size() + " entries, signature verified", entries)
                    : new OfficialCatalogue(Status.TAMPERED, "the signature does not match the entries", entries);
        } catch (Exception e) {
            return new OfficialCatalogue(Status.TAMPERED, "could not read the catalogue: " + e.getMessage(), new ArrayList<>());
        }
    }


    /** Where the app looks for the publisher's public key, and where the catalogue file lives. */
    public static Path keyFile() {
        return com.dsx.core.AppPaths.root().resolve("catalogue-public.key");
    }

    public static Path catalogueFile() {
        return com.dsx.core.AppPaths.root().resolve("official-catalogue.json");
    }

    /** The publisher's key if it is installed, otherwise null. A missing key means nothing can be called official. */
    public static PublicKey publisherKey() {
        try {
            Path p = keyFile();
            if (Files.isRegularFile(p)) {
                return PackageSignature.publicKey(new String(Files.readAllBytes(p), StandardCharsets.UTF_8));
            }
            java.io.InputStream in = OfficialCatalogue.class.getResourceAsStream("/catalogue-public.key");
            if (in != null) {
                try (java.io.InputStream stream = in) {
                    return PackageSignature.publicKey(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
        } catch (Exception e) {
            System.err.println("catalogue key unreadable (" + e.getMessage() + ")");
        }
        return null;
    }

    public static OfficialCatalogue loadInstalled() {
        return load(catalogueFile(), publisherKey());
    }

    /** The exact bytes that are signed: the entries array, serialised the same way every time. */
    public static String canonical(List<Object> entries) {
        return Json.write(entries);
    }

    /** True only when the file's bytes are the ones the catalogue pinned. */
    public static boolean matches(Entry entry, Path file) {
        if (entry == null || entry.sha256 == null || entry.sha256.isEmpty()) return false;
        try {
            return entry.sha256.equalsIgnoreCase(PackageSignature.sha256(file));
        } catch (Exception e) {
            return false;
        }
    }
}
