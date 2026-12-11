package com.dsx.core;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Where the app reads an asset from: the assets folder that ships beside the application first, then the jar.
 *
 * <p>An edition's package carries its own asset set - wallpapers, theme renders, skin previews - in a folder beside the
 * executable. This resolves one of those before it falls back to the copy inside the jar, so a bundled asset is what the
 * app actually shows rather than dead weight in the installer. The folder is
 * {@code <application dir>/assets}, overridable with {@code -Ddsx.bundleAssets=<dir>}; with no folder the app behaves
 * exactly as it did before, reading from the jar.
 */
public final class BundleAssets {

    private BundleAssets() {
    }

    /** The assets folder of this installation, or null when there is none. */
    public static Path root() {
        String override = com.dsx.core.BuildFlags.testProperty("dsx.bundleAssets", "");
        if (!override.isBlank()) {
            Path p = Paths.get(override);
            return Files.isDirectory(p) ? p : null;
        }
        try {
            Path jar = Paths.get(BundleAssets.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            Path dir = Files.isDirectory(jar) ? jar : jar.getParent();
            // Beside the jar first, then the application folder above it: a package puts the jar in lib/ and the
            // asset set in assets/ next to that folder.
            for (Path candidate : new Path[]{dir.resolve("assets"), dir.resolve("..").resolve("assets")}) {
                Path assets = candidate.normalize();
                if (Files.isDirectory(assets)) return assets;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /** The bundled file for a relative path, or null when this installation does not carry it. */
    public static Path file(String relative) {
        if (relative != null && !relative.isBlank()) {
            try {
                Path direct = Paths.get(relative);
                // A file the user picked from their own device is not under the assets folder, and it is still a real
                // file: honouring it here is what lets a chosen video or image reach the desktop surface.
                if (direct.isAbsolute() && Files.isRegularFile(direct)) return direct;
            } catch (Exception ignored) {
                // not a path this platform accepts; fall through to the bundled lookup
            }
        }
        Path root = root();
        if (root == null || relative == null || relative.isBlank()) return null;
        Path p = root.resolve(relative).normalize();
        if (!p.startsWith(root)) return null; // no climbing out of the assets folder
        return Files.isRegularFile(p) ? p : null;
    }

    /** The bundled files under a relative folder, sorted, or an empty list when there is no such folder. */
    public static List<Path> files(String relative) {
        Path root = root();
        List<Path> out = new ArrayList<>();
        if (root == null) return out;
        Path dir = root.resolve(relative).normalize();
        if (!dir.startsWith(root) || !Files.isDirectory(dir)) return out;
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(Files::isRegularFile).sorted().forEach(out::add);
        } catch (IOException e) {
            return out;
        }
        return out;
    }

    /** The bundled subfolders of a relative folder, sorted, or an empty list when there is no such folder. */
    public static List<Path> folders(String relative) {
        Path root = root();
        List<Path> out = new ArrayList<>();
        if (root == null) return out;
        Path dir = root.resolve(relative).normalize();
        if (!dir.startsWith(root) || !Files.isDirectory(dir)) return out;
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(Files::isDirectory).sorted().forEach(out::add);
        } catch (IOException e) {
            return out;
        }
        return out;
    }

    /**
     * The bytes for a relative path: the bundled file when the installation carries one, otherwise the jar resource of
     * the same name, otherwise null. The caller cannot tell which it got, which is the point.
     */
    public static InputStream open(String relative) throws IOException {
        Path bundled = file(relative);
        if (bundled != null) return new ByteArrayInputStream(Files.readAllBytes(bundled));
        InputStream in = BundleAssets.class.getResourceAsStream("/" + relative);
        return in;
    }
}
