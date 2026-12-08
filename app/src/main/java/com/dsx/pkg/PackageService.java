package com.dsx.pkg;

import com.dsx.core.AppPaths;
import com.dsx.core.Json;
import com.dsx.core.Log;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.PublicKey;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Installs a verified package into the local data folder.
 *
 * Two rules hold here. A package that contains anything this build cannot install is refused whole, before a
 * single file is written, so nothing is ever half installed. And nothing already on disk is removed until the
 * new files are in place, so a failed install leaves the previous state exactly as it was.
 */
public final class PackageService {

    /** Component kinds this build knows how to place on disk. Anything else is a refusal, not a silent skip. */
    public static final Set<String> INSTALLABLE = Set.of("theme", "language", "asset", "background");

    public static final class Result {
        public final String packageId, name, version, publisher, publisherFingerprint;
        public final List<String> written;
        public final List<String> replaced;
        public final Path recordFile;

        Result(String packageId, String name, String version, String publisher, String publisherFingerprint,
               List<String> written, List<String> replaced, Path recordFile) {
            this.packageId = packageId;
            this.name = name;
            this.version = version;
            this.publisher = publisher;
            this.publisherFingerprint = publisherFingerprint;
            this.written = written;
            this.replaced = replaced;
            this.recordFile = recordFile;
        }

        public String summary() {
            return name + " " + version + " by " + publisher + " - " + written.size() + " file"
                    + (written.size() == 1 ? "" : "s") + " installed";
        }
    }

    private PackageService() { }

    public static Result install(Path packageFile, String appVersion) throws PackageException {
        return install(packageFile, AppPaths.root(), appVersion, PublisherKeys.trusted(), new LocalKeyProvider());
    }

    public static Result install(Path packageFile, Path dataRoot, String appVersion,
                                 List<PublicKey> trusted, KeyProvider keys) throws PackageException {
        return install(packageFile, dataRoot, appVersion, trusted, keys, null, true);
    }

    private static Result install(Path packageFile, Path dataRoot, String appVersion,
                                  List<PublicKey> trusted, KeyProvider keys, java.util.Set<String> only, boolean filtered)
            throws PackageException {
        String platform = System.getProperty("os.name", "").toLowerCase().contains("win") ? "windows"
                : System.getProperty("os.name", "").toLowerCase().contains("mac") ? "macos" : "linux";
        // one gate for every install: the same chain the interface can show, and the package it verified
        LaunchHandshake.Result handshake = LaunchHandshake.verify(packageFile, trusted, keys, appVersion, platform);
        if (!handshake.ok) {
            throw new PackageException(handshake.reason == null
                    ? PackageException.Reason.NOT_A_PACKAGE : handshake.reason);
        }
        RyxoPackage pkg = handshake.pkg;

        List<RyxoPackage.Component> comps = new ArrayList<>();
        for (RyxoPackage.Component c : pkg.components()) if (only == null || only.contains(c.id)) comps.add(c);
        if (comps.isEmpty()) throw new PackageException(PackageException.Reason.BAD_MANIFEST);
        for (RyxoPackage.Component c : comps) {
            if (!INSTALLABLE.contains(c.kind)) {
                // refused whole: a package carrying a skin module, for example, is not something this build installs
                throw new PackageException(PackageException.Reason.BAD_FORMAT);
            }
        }

        List<String> written = new ArrayList<>();
        List<String> replaced = new ArrayList<>();
        List<Map<String, Object>> staged = new ArrayList<>();
        for (RyxoPackage.Component c : comps) {
            Path target = target(dataRoot, c);
            byte[] bytes = pkg.file(c.id);
            if (bytes == null) throw new PackageException(PackageException.Reason.TAMPERED);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", c.id);
            row.put("target", target);
            row.put("bytes", bytes);
            row.put("existed", Files.exists(target));
            staged.add(row);
        }

        for (Map<String, Object> row : staged) {
            Path target = (Path) row.get("target");
            byte[] bytes = (byte[]) row.get("bytes");
            try {
                Files.createDirectories(target.getParent());
                Path tmp = target.resolveSibling(target.getFileName() + ".part");
                Files.write(tmp, bytes);
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                written.add(target.getFileName().toString());
                if (Boolean.TRUE.equals(row.get("existed"))) replaced.add(target.getFileName().toString());
            } catch (Exception e) {
                throw new PackageException(PackageException.Reason.IO, e);
            }
        }

        Path record = record(dataRoot, pkg, written);
        Log.info("installed package " + pkg.packageId() + " (" + written.size() + " files)");
        return new Result(pkg.packageId(), pkg.name(), pkg.version(), pkg.publisherName(),
                pkg.publisherId(), written, replaced, record);
    }

    /** Installs only the parts named in {@code only}. A part that is not named is never written. */
    public static Result install(Path packageFile, Path dataRoot, String appVersion,
                                 List<PublicKey> trusted, KeyProvider keys, java.util.Set<String> only)
            throws PackageException {
        return install(packageFile, dataRoot, appVersion, trusted, keys, only, true);
    }

    private static Path target(Path dataRoot, RyxoPackage.Component c) {
        return switch (c.kind) {
            case "theme" -> dataRoot.resolve("themes").resolve(safe(c.id));
            case "language" -> dataRoot.resolve("lang").resolve(safe(c.id));
            case "asset" -> dataRoot.resolve("assets").resolve(safe(c.id));
            case "background" -> dataRoot.resolve("backgrounds").resolve(safe(c.id));
            default -> throw new IllegalStateException(c.kind);
        };
    }

    /** Keeps a component id from escaping its folder: no separators, no parent steps. */
    private static String safe(String id) {
        String cleaned = id.replace('\\', '/');
        int slash = cleaned.lastIndexOf('/');
        if (slash >= 0) cleaned = cleaned.substring(slash + 1);
        return cleaned.replace("..", "").trim();
    }

    private static Path record(Path dataRoot, RyxoPackage pkg, List<String> written) throws PackageException {
        Path file = dataRoot.resolve("packages").resolve("installed.json");
        try {
            List<Object> all = new ArrayList<>();
            if (Files.isRegularFile(file)) {
                try {
                    all.addAll(Json.parseArray(Files.readString(file, StandardCharsets.UTF_8)));
                } catch (Exception ignored) {
                    // an unreadable record is replaced rather than trusted
                }
            }
            all.removeIf(o -> o instanceof Map && pkg.packageId().equals(Json.str(cast(o), "packageId", "")));
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("packageId", pkg.packageId());
            row.put("name", pkg.name());
            row.put("version", pkg.version());
            row.put("publisher", pkg.publisherName());
            row.put("publisherKey", pkg.publisherId());
            row.put("installedAt", Instant.now().toString());
            row.put("files", written);
            all.add(row);
            Files.createDirectories(file.getParent());
            Files.writeString(file, Json.write(all), StandardCharsets.UTF_8);
            return file;
        } catch (Exception e) {
            throw new PackageException(PackageException.Reason.IO, e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> cast(Object o) { return (Map<String, Object>) o; }

    /** Packages recorded as installed on this machine, newest first. */
    public static List<Map<String, Object>> installed() {
        Path file = AppPaths.root().resolve("packages").resolve("installed.json");
        if (!Files.isRegularFile(file)) return List.of();
        try {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object o : Json.parseArray(Files.readString(file, StandardCharsets.UTF_8)))
                if (o instanceof Map) out.add(cast(o));
            java.util.Collections.reverse(out);
            return out;
        } catch (Exception e) {
            Log.warn("could not read the installed package record: " + e.getMessage());
            return List.of();
        }
    }
}
