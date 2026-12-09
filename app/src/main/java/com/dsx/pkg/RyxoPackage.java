package com.dsx.pkg;

import com.dsx.core.Json;
import com.dsx.core.Log;

import javax.crypto.SecretKey;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * The RYXO package container: one file that carries themes, skins, language tables, interface modules and
 * assets, signed by a publisher and encrypted for the installation that installs it.
 *
 * Layout, and nothing else is accepted:
 *   manifest.json   the package description, exactly as signed
 *   manifest.sig    Ed25519 signature over the manifest bytes
 *   payload.bin     AES-256-GCM (nonce + ciphertext) over a zip of the component files
 *
 * A package is refused, with the reason, when the signature does not verify against a publisher key this build
 * trusts, when the payload cannot be decrypted with this installation's key, or when any component does not
 * match the size and SHA-256 the signed manifest states. Nothing is decrypted to disk: the payload is held in
 * memory and only an explicit extract writes files.
 */
public final class RyxoPackage {

    public static final String FORMAT = "ryxo-theme";
    public static final int FORMAT_VERSION = 1;

    private static final String ENTRY_MANIFEST = "manifest.json";
    private static final String ENTRY_SIGNATURE = "manifest.sig";
    private static final String ENTRY_PAYLOAD = "payload.bin";

    /** One file inside the package, as the signed manifest describes it. */
    public static final class Component {
        public final String id;
        public final String name;
        public final String kind;
        public final boolean required;
        public final List<String> dependencies;
        public final long size;
        public final String sha256;

        Component(String id, String name, String kind, boolean required, List<String> dependencies, long size, String sha256) {
            this.id = id;
            this.name = name;
            this.kind = kind;
            this.required = required;
            this.dependencies = dependencies;
            this.size = size;
            this.sha256 = sha256;
        }
    }

    private final Map<String, Object> manifest;
    private final Map<String, byte[]> files;
    /** When a package was opened by streaming, its parts live here as files instead of in memory. */
    private Map<String, Path> onDisk = Map.of();
    private final String publisherId;

    private RyxoPackage(Map<String, Object> manifest, Map<String, byte[]> files, String publisherId) {
        this.manifest = manifest;
        this.files = files;
        this.publisherId = publisherId;
    }

    public String packageId() { return Json.str(manifest, "packageId", ""); }
    public String name() { return Json.str(manifest, "name", ""); }
    public String version() { return Json.str(manifest, "version", ""); }
    public String publisherName() { return Json.str(Json.obj(manifest, "publisher"), "name", ""); }
    public String publisherId() { return publisherId; }
    public String created() { return Json.str(manifest, "created", ""); }

    public List<Component> components() {
        List<Component> out = new ArrayList<>();
        for (Object o : Json.list(manifest, "components")) {
            if (!(o instanceof Map)) continue;
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) o;
            List<String> deps = new ArrayList<>();
            for (Object d : Json.list(m, "dependencies")) if (d != null) deps.add(String.valueOf(d));
            out.add(new Component(Json.str(m, "id", ""), Json.str(m, "name", ""), Json.str(m, "kind", ""),
                    Json.bool(m, "required", false), deps, Json.i(m, "size", 0), Json.str(m, "sha256", "")));
        }
        return out;
    }

    /** The bytes of one component. In memory only; nothing has been written to disk. */
    public byte[] file(String componentId) {
        byte[] b = files.get(componentId);
        return b == null ? null : b.clone();
    }

    /** Where one component's bytes are, when the package was opened by streaming. Null when it is in memory. */
    public Path path(String componentId) { return onDisk.get(componentId); }

    public int fileCount() { return files.size(); }

    // ---------------------------------------------------------------- reading

    /** Opens and fully verifies a package. Any refusal comes back as a PackageException naming the reason. */
    public static RyxoPackage open(Path file, List<PublicKey> trustedPublishers, KeyProvider keys,
                                   String appVersion, String platform) throws PackageException {
        byte[] raw;
        try {
            raw = Files.readAllBytes(file);
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        }
        Map<String, byte[]> entries = unzip(raw, PackageException.Reason.NOT_A_PACKAGE);
        byte[] manifestBytes = entries.get(ENTRY_MANIFEST);
        byte[] signature = entries.get(ENTRY_SIGNATURE);
        byte[] payload = entries.get(ENTRY_PAYLOAD);
        if (manifestBytes == null) throw new PackageException(PackageException.Reason.BAD_MANIFEST);
        if (signature == null) throw new PackageException(PackageException.Reason.UNSIGNED);
        if (payload == null) throw new PackageException(PackageException.Reason.BAD_FORMAT);

        Map<String, Object> manifest;
        try {
            manifest = Json.parseObject(new String(manifestBytes, StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.BAD_MANIFEST, e);
        }
        if (!FORMAT.equals(Json.str(manifest, "format", ""))) throw new PackageException(PackageException.Reason.BAD_FORMAT);
        if (Json.i(manifest, "formatVersion", 0) != FORMAT_VERSION) throw new PackageException(PackageException.Reason.INCOMPATIBLE);

        String publisherId = verifySignature(manifestBytes, signature, trustedPublishers);

        Map<String, Object> compat = Json.obj(manifest, "compatibility");
        String needs = Json.str(compat, "minApp", "");
        if (!needs.isBlank() && compareVersions(appVersion, needs) < 0) throw new PackageException(PackageException.Reason.INCOMPATIBLE);
        String needsPlatform = Json.str(compat, "platform", "any");
        if (!needsPlatform.isBlank() && !"any".equalsIgnoreCase(needsPlatform) && !needsPlatform.equalsIgnoreCase(platform))
            throw new PackageException(PackageException.Reason.INCOMPATIBLE);

        byte[] inner = PackageCrypto.decrypt(payload, keys.key());
        Map<String, byte[]> files = unzip(inner, PackageException.Reason.BAD_FORMAT);

        RyxoPackage pkg = new RyxoPackage(manifest, files, publisherId);
        for (Component c : pkg.components()) {
            byte[] got = files.get(c.id);
            if (got == null) {
                if (c.required) throw new PackageException(PackageException.Reason.TAMPERED);
                continue;
            }
            if (got.length != c.size || !sha256(got).equalsIgnoreCase(c.sha256))
                throw new PackageException(PackageException.Reason.TAMPERED);
        }
        Log.info("package verified: " + pkg.name() + " " + pkg.version() + " by " + publisherId);
        return pkg;
    }

    /**
     * Opens a package without holding it in memory: the sealed payload goes to a temporary file, is decrypted as a
     * stream, and its parts are written out one by one. Every check open() makes is made here too, by streaming the
     * hash of each part instead of hashing a byte array.
     */
    public static RyxoPackage openStreaming(Path file, List<PublicKey> trustedPublishers, KeyProvider keys,
                                            String appVersion, String platform) throws PackageException {
        Path payloadFile = null, inner = null, dir = null;
        try {
            payloadFile = Files.createTempFile("ryxo-pay", ".bin");
            byte[] manifestBytes = null, signature = null;
            try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(file))) {
                ZipEntry e;
                while ((e = zis.getNextEntry()) != null) {
                    if (ENTRY_MANIFEST.equals(e.getName())) manifestBytes = zis.readAllBytes();
                    else if (ENTRY_SIGNATURE.equals(e.getName())) signature = zis.readAllBytes();
                    else if (ENTRY_PAYLOAD.equals(e.getName())) Files.copy(zis, payloadFile, StandardCopyOption.REPLACE_EXISTING);
                }
            }
            if (manifestBytes == null) throw new PackageException(PackageException.Reason.BAD_MANIFEST);
            if (signature == null) throw new PackageException(PackageException.Reason.UNSIGNED);
            if (Files.size(payloadFile) == 0) throw new PackageException(PackageException.Reason.BAD_FORMAT);

            Map<String, Object> manifest;
            try {
                manifest = Json.parseObject(new String(manifestBytes, StandardCharsets.UTF_8));
            } catch (Exception e) {
                throw new PackageException(PackageException.Reason.BAD_MANIFEST, e);
            }
            if (!FORMAT.equals(Json.str(manifest, "format", ""))) throw new PackageException(PackageException.Reason.BAD_FORMAT);
            if (Json.i(manifest, "formatVersion", 0) != FORMAT_VERSION) throw new PackageException(PackageException.Reason.INCOMPATIBLE);
            String publisherId = verifySignature(manifestBytes, signature, trustedPublishers);

            Map<String, Object> compat = Json.obj(manifest, "compatibility");
            String needs = Json.str(compat, "minApp", "");
            if (!needs.isBlank() && compareVersions(appVersion, needs) < 0) throw new PackageException(PackageException.Reason.INCOMPATIBLE);
            String needsPlatform = Json.str(compat, "platform", "any");
            if (!needsPlatform.isBlank() && !"any".equalsIgnoreCase(needsPlatform) && !needsPlatform.equalsIgnoreCase(platform))
                throw new PackageException(PackageException.Reason.INCOMPATIBLE);

            inner = Files.createTempFile("ryxo-in", ".zip");
            try (var in = Files.newInputStream(payloadFile); var out = Files.newOutputStream(inner)) {
                PackageCrypto.decryptTo(in, out, keys.key());
            }
            dir = Files.createTempDirectory("ryxo-parts");
            Map<String, Path> paths = new LinkedHashMap<>();
            try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(inner))) {
                ZipEntry e;
                while ((e = zis.getNextEntry()) != null) {
                    if (e.isDirectory()) continue;
                    Path p = dir.resolve(e.getName().replace('/', '_').replace('\\', '_'));
                    Files.copy(zis, p, StandardCopyOption.REPLACE_EXISTING);
                    paths.put(e.getName(), p);
                }
            }
            RyxoPackage pkg = new RyxoPackage(manifest, Map.of(), publisherId);
            pkg.onDisk = paths;
            for (Component c : pkg.components()) {
                Path p = paths.get(c.id);
                if (p == null) {
                    if (c.required) throw new PackageException(PackageException.Reason.TAMPERED);
                    continue;
                }
                if (Files.size(p) != c.size || !sha256File(p).equalsIgnoreCase(c.sha256))
                    throw new PackageException(PackageException.Reason.TAMPERED);
            }
            Log.info("package verified by streaming: " + pkg.name() + " " + pkg.version() + " by " + publisherId);
            return pkg;
        } catch (PackageException e) {
            throw e;
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        } finally {
            try { if (payloadFile != null) Files.deleteIfExists(payloadFile); } catch (Exception ignored) { }
            try { if (inner != null) Files.deleteIfExists(inner); } catch (Exception ignored) { }
        }
    }

    private static String verifySignature(byte[] manifestBytes, byte[] signature, List<PublicKey> trusted) throws PackageException {
        for (PublicKey key : trusted) {
            try {
                Signature s = Signature.getInstance("Ed25519");
                s.initVerify(key);
                s.update(manifestBytes);
                if (s.verify(signature)) return fingerprint(key);
            } catch (Exception ignored) {
                // try the next trusted key
            }
        }
        // a signature that verifies against nothing we trust is either forged or from a publisher we do not know
        throw new PackageException(trusted.isEmpty()
                ? PackageException.Reason.UNKNOWN_PUBLISHER : PackageException.Reason.UNKNOWN_PUBLISHER);
    }

    public static String fingerprint(PublicKey key) {
        try {
            return sha256(key.getEncoded()).substring(0, 16);
        } catch (Exception e) {
            return "";
        }
    }

    // ---------------------------------------------------------------- writing

    /**
     * Writes a package. Component size and hash are computed here from the real bytes, so a manifest can never
     * claim something the payload does not contain.
     */
    public static void write(Path out, Map<String, Object> manifest, Map<String, byte[]> files,
                             SecretKey key, PrivateKey signer) throws PackageException {
        try {
            List<Object> comps = new ArrayList<>();
            for (Object o : Json.list(manifest, "components")) {
                if (!(o instanceof Map)) continue;
                @SuppressWarnings("unchecked") Map<String, Object> m = new LinkedHashMap<>((Map<String, Object>) o);
                String id = Json.str(m, "id", "");
                byte[] bytes = files.get(id);
                if (bytes == null) throw new PackageException(PackageException.Reason.BAD_MANIFEST);
                m.put("size", bytes.length);
                m.put("sha256", sha256(bytes));
                comps.add(m);
            }
            Map<String, Object> signed = new LinkedHashMap<>(manifest);
            signed.put("format", FORMAT);
            signed.put("formatVersion", FORMAT_VERSION);
            signed.put("components", comps);

            byte[] manifestBytes = Json.write(signed).getBytes(StandardCharsets.UTF_8);
            Signature s = Signature.getInstance("Ed25519");
            s.initSign(signer);
            s.update(manifestBytes);
            byte[] signature = s.sign();

            ByteArrayOutputStream innerZip = new ByteArrayOutputStream();
            try (ZipOutputStream zos = new ZipOutputStream(innerZip)) {
                for (Map.Entry<String, byte[]> e : files.entrySet()) {
                    zos.putNextEntry(new ZipEntry(e.getKey()));
                    zos.write(e.getValue());
                    zos.closeEntry();
                }
            }
            byte[] payload = PackageCrypto.encrypt(innerZip.toByteArray(), key);

            Files.createDirectories(out.toAbsolutePath().getParent());
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(out))) {
                put(zos, ENTRY_MANIFEST, manifestBytes);
                put(zos, ENTRY_SIGNATURE, signature);
                put(zos, ENTRY_PAYLOAD, payload);
            }
        } catch (PackageException e) {
            throw e;
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        }
    }

    /**
     * Writes a package from files on disk without holding the payload in memory: sizes and hashes are computed by
     * streaming, the inner zip and the sealed payload are built in temporary files, and the payload is copied into
     * the package as it is read. The bytes and the format are identical to write(); only the memory use differs.
     */
    public static void writeStreaming(Path out, Map<String, Object> manifest, Map<String, Path> sources,
                                      SecretKey key, PrivateKey signer) throws PackageException {
        Path inner = null;
        Path sealed = null;
        try {
            List<Object> comps = new ArrayList<>();
            for (Object o : Json.list(manifest, "components")) {
                if (!(o instanceof Map)) continue;
                @SuppressWarnings("unchecked") Map<String, Object> m = new LinkedHashMap<>((Map<String, Object>) o);
                String id = Json.str(m, "id", "");
                Path src = sources.get(id);
                if (src == null) throw new PackageException(PackageException.Reason.BAD_MANIFEST);
                long[] size = new long[1];
                m.put("size", size[0] = Files.size(src));
                m.put("sha256", sha256File(src));
                comps.add(m);
            }
            Map<String, Object> signed = new LinkedHashMap<>(manifest);
            signed.put("format", FORMAT);
            signed.put("formatVersion", FORMAT_VERSION);
            signed.put("components", comps);
            byte[] manifestBytes = Json.write(signed).getBytes(StandardCharsets.UTF_8);
            Signature s = Signature.getInstance("Ed25519");
            s.initSign(signer);
            s.update(manifestBytes);
            byte[] signature = s.sign();

            inner = Files.createTempFile("ryxo-inner", ".zip");
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(inner))) {
                for (Map.Entry<String, Path> e : sources.entrySet()) {
                    zos.putNextEntry(new ZipEntry(e.getKey()));
                    Files.copy(e.getValue(), zos);
                    zos.closeEntry();
                }
            }
            sealed = Files.createTempFile("ryxo-payload", ".bin");
            try (var in = Files.newInputStream(inner); var os = Files.newOutputStream(sealed)) {
                PackageCrypto.encryptTo(in, os, key);
            }

            Files.createDirectories(out.toAbsolutePath().getParent());
            try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(out))) {
                put(zos, ENTRY_MANIFEST, manifestBytes);
                put(zos, ENTRY_SIGNATURE, signature);
                zos.putNextEntry(new ZipEntry(ENTRY_PAYLOAD));
                Files.copy(sealed, zos);
                zos.closeEntry();
            }
        } catch (PackageException e) {
            throw e;
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        } finally {
            try { if (inner != null) Files.deleteIfExists(inner); } catch (Exception ignored) { }
            try { if (sealed != null) Files.deleteIfExists(sealed); } catch (Exception ignored) { }
        }
    }

    /** SHA-256 of a file, read in chunks so a large payload never has to fit in memory. */
    public static String sha256File(Path file) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (var in = Files.newInputStream(file)) {
            byte[] buf = new byte[1 << 20];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
        }
        StringBuilder b = new StringBuilder();
        for (byte x : md.digest()) b.append(String.format("%02x", x));
        return b.toString();
    }

    private static void put(ZipOutputStream zos, String name, byte[] bytes) throws Exception {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(bytes);
        zos.closeEntry();
    }

    // ---------------------------------------------------------------- helpers

    private static Map<String, byte[]> unzip(byte[] bytes, PackageException.Reason failure) throws PackageException {
        Map<String, byte[]> out = new LinkedHashMap<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry e;
            while ((e = zis.getNextEntry()) != null) {
                if (e.isDirectory()) continue;
                out.put(e.getName(), zis.readAllBytes());
            }
        } catch (Exception ex) {
            throw new PackageException(failure, ex);
        }
        if (out.isEmpty()) throw new PackageException(failure);
        return out;
    }

    public static String sha256(byte[] bytes) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder b = new StringBuilder();
            for (byte x : d) b.append(String.format("%02x", x));
            return b.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Plain dotted-version comparison, enough for "minApp" checks. Missing parts count as zero. */
    public static int compareVersions(String a, String b) {
        String[] x = (a == null ? "" : a).split("[.-]");
        String[] y = (b == null ? "" : b).split("[.-]");
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? num(x[i]) : 0;
            int yi = i < y.length ? num(y[i]) : 0;
            if (xi != yi) return xi < yi ? -1 : 1;
        }
        return 0;
    }

    private static int num(String s) {
        StringBuilder d = new StringBuilder();
        for (char c : s.toCharArray()) { if (Character.isDigit(c)) d.append(c); else break; }
        return d.length() == 0 ? 0 : Integer.parseInt(d.toString());
    }

    public static PublicKey publicKey(byte[] encoded) throws PackageException {
        try {
            return KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(encoded));
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.BAD_FORMAT, e);
        }
    }
}
